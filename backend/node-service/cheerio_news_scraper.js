'use strict';

const crypto = require('node:crypto');
const { URL } = require('node:url');
let cheerio = null;
try {
  cheerio = require('cheerio');
} catch (_) {
  cheerio = null;
}
const {
  BALASORE_DISTRICT_PATTERN,
  NEWS_SECTIONS,
  detectBalasoreBlock,
  classifyBalasoreNewsSection,
  computeRegionalCurationMetadata,
  normalizeNewsSectionKey,
  filterNewsBySection,
  summarizeSectionCounts,
  parseRssFeedXml,
} = require('./news_scraper');

const SCRAPED_NEWS_SCHEMA = Object.freeze({
  schemaName: 'BalasoreScrapedNewsArticle',
  version: '1.0.0',
  requiredFields: ['title', 'summary', 'category', 'timestamp'],
  fields: {
    id: { type: 'string', description: 'Deterministic SHA-1 identifier for deduplication' },
    title: { type: 'string', description: 'Cleaned headline text from the Balasore news portal' },
    summary: { type: 'string', description: 'Concise article excerpt or deck (max 280 chars)' },
    category: {
      type: 'string',
      enum: NEWS_SECTIONS,
      description: 'Normalized regional section (Local News, Weather, Politics, Sports, Tourism, Community Updates)',
    },
    timestamp: { type: 'string', format: 'date-time', description: 'ISO-8601 UTC publication or scrape timestamp' },
    source: { type: 'string', description: 'Publishing Balasore / Odisha news portal name' },
    sourceId: { type: 'string', description: 'Allowlisted portal identifier' },
    url: { type: 'string', format: 'uri', description: 'Canonical sanitized HTTP/HTTPS article URL' },
    imageUrl: { type: 'string', nullable: true, description: 'Thumbnail URL if available' },
    region: { type: 'string', description: 'Detected Balasore block (e.g., CHANDIPUR, REMUNA, NILAGIRI, BALASORE_TOWN)' },
    isBreaking: { type: 'boolean', description: 'Urgency flag for storm, flood, or breaking advisories' },
    ingestionMethod: { type: 'string', description: 'CHEERIO_HTML_SCRAPER or RSS_FALLBACK' },
  },
});

const BALASORE_PORTAL_SOURCES = Object.freeze([
  {
    id: 'odishatv_balasore',
    name: 'OdishaTV Balasore',
    type: 'HTML',
    url: 'https://odishatv.in/tag/balasore',
    baseOrigin: 'https://odishatv.in',
    alwaysDistrictRelevant: true,
    reliabilityTier: 'TIER_1_BROADCAST',
  },
  {
    id: 'kalingatv_balasore',
    name: 'KalingaTV Balasore',
    type: 'HTML',
    url: 'https://kalingatv.com/tag/balasore/',
    baseOrigin: 'https://kalingatv.com',
    alwaysDistrictRelevant: true,
    reliabilityTier: 'TIER_1_BROADCAST',
  },
  {
    id: 'sambad_balasore',
    name: 'Sambad English',
    type: 'HTML',
    url: 'https://sambadenglish.com/tag/balasore/',
    baseOrigin: 'https://sambadenglish.com',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
  },
  {
    id: 'pragativadi_balasore',
    name: 'Pragativadi Balasore',
    type: 'HTML',
    url: 'https://pragativadi.com/tag/balasore/',
    baseOrigin: 'https://pragativadi.com',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
  },
  {
    id: 'orissapost_balasore',
    name: 'OrissaPOST Balasore',
    type: 'HTML',
    url: 'https://www.orissapost.com/tag/balasore/',
    baseOrigin: 'https://www.orissapost.com',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
  },
  {
    id: 'dharitri_north_odisha',
    name: 'Dharitri North Odisha',
    type: 'HTML',
    url: 'https://www.dharitri.com/category/balasore/',
    baseOrigin: 'https://www.dharitri.com',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
  },
]);

function normalizeText(value) {
  return String(value || '')
    .replace(/\u00a0/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function sanitizeHttpUrl(rawUrl, baseOrigin = '') {
  const raw = normalizeText(rawUrl);
  if (!raw || raw.startsWith('data:') || raw.startsWith('javascript:')) return '';
  try {
    const parsed = baseOrigin ? new URL(raw, baseOrigin) : new URL(raw);
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return parsed.href;
    }
  } catch (_) {}
  return '';
}

function parseTimestampToIso(rawTimestamp, fallbackIso) {
  const cleaned = normalizeText(rawTimestamp);
  if (cleaned) {
    const parsed = Date.parse(cleaned);
    if (Number.isFinite(parsed)) {
      return new Date(parsed).toISOString();
    }
  }
  return fallbackIso || new Date().toISOString();
}

function buildScrapedArticleId(title, sourceId) {
  const hash = crypto
    .createHash('sha1')
    .update(`${String(sourceId || 'portal')}:${String(title || '').toLowerCase()}`)
    .digest('hex')
    .slice(0, 12);
  return `scraped_${hash}`;
}

function decodeHtmlEntities(text) {
  return String(text || '')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;|&apos;/gi, "'")
    .replace(/&nbsp;/gi, ' ');
}

function stripHtmlTags(fragment) {
  return normalizeText(decodeHtmlEntities(String(fragment || '').replace(/<[^>]*>/g, ' ')));
}

function extractAttr(attrsString, attrName) {
  const re = new RegExp(`(?:^|\\s)${attrName}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^\\s>]+))`, 'i');
  const m = String(attrsString || '').match(re);
  return m ? (m[1] ?? m[2] ?? m[3] ?? '') : '';
}

function extractTagContent(blockHtml, tagPattern) {
  const re = new RegExp(`<(${tagPattern})\\b([^>]*)>([\\s\\S]*?)<\\/\\1>`, 'i');
  const m = blockHtml.match(re);
  return m ? { tag: m[1], attrs: m[2] || '', inner: m[3] || '' } : null;
}

function scrapePortalHtmlWithoutCheerio(html, { baseOrigin, limit, pushArticle }) {
  const blocks = [];
  const articleRe = /<article\b[^>]*>([\s\S]*?)<\/article>/gi;
  let match;
  while ((match = articleRe.exec(html)) !== null) {
    blocks.push(match[1]);
  }

  if (blocks.length === 0) {
    const cardDivRe = /<div\b[^>]*class\s*=\s*["'][^"']*(?:story-card|news-card|td_module_wrap|listing-item|category-post|post)[^"']*["'][^>]*>([\s\S]*?)<\/div>/gi;
    while ((match = cardDivRe.exec(html)) !== null) {
      blocks.push(match[1]);
    }
  }

  for (const block of blocks) {
    if (blocks.length > 0 && pushArticle.count() >= limit) break;
    let rawTitle = '';
    let rawHref = '';

    const headingMatch = block.match(/<(h[1-4])\b[^>]*>([\s\S]*?)<\/\1>/i);
    if (headingMatch) {
      const headingInner = headingMatch[2];
      const anchorInHeading = extractTagContent(headingInner, 'a');
      if (anchorInHeading) {
        rawHref = extractAttr(anchorInHeading.attrs, 'href');
        rawTitle = stripHtmlTags(anchorInHeading.inner);
      } else {
        rawTitle = stripHtmlTags(headingInner);
      }
    }

    if (!rawHref) {
      const anyAnchor = extractTagContent(block, 'a');
      if (anyAnchor) {
        rawHref = extractAttr(anyAnchor.attrs, 'href');
        if (!rawTitle) rawTitle = stripHtmlTags(anyAnchor.inner);
      }
    }

    const pExcerptMatch = block.match(/<p\b[^>]*class\s*=\s*["'][^"']*(?:summary|excerpt|story-summary|entry-summary)[^"']*["'][^>]*>([\s\S]*?)<\/p>/i);
    const pAnyMatch = pExcerptMatch || block.match(/<p\b[^>]*>([\s\S]*?)<\/p>/i);
    const rawSummary = pAnyMatch ? stripHtmlTags(pAnyMatch[1]) : rawTitle;

    const imgMatch = block.match(/<img\b([^>]*)>/i);
    const imgAttrs = imgMatch ? imgMatch[1] : '';
    const rawImgSrc = extractAttr(imgAttrs, 'data-src') || extractAttr(imgAttrs, 'data-lazy-src') || extractAttr(imgAttrs, 'src');

    const timeTag = extractTagContent(block, 'time');
    let rawTime = '';
    if (timeTag) {
      rawTime = extractAttr(timeTag.attrs, 'datetime') || extractAttr(timeTag.attrs, 'data-time') || stripHtmlTags(timeTag.inner);
    }

    const catMatch = block.match(/<[^>]+class\s*=\s*["'][^"']*(?:category|cat-links|badge|tag|post-category)[^"']*["'][^>]*>([\s\S]*?)<\/[^>]+>/i);
    const categoryHint = catMatch ? stripHtmlTags(catMatch[1]) : '';

    pushArticle({
      title: rawTitle,
      summary: rawSummary,
      url: sanitizeHttpUrl(rawHref, baseOrigin),
      imageUrl: sanitizeHttpUrl(rawImgSrc, baseOrigin) || null,
      rawTime,
      categoryHint,
    });
  }

  if (pushArticle.count() < limit) {
    const headingAnchorRe = /<(h[23])\b[^>]*>[\s\S]*?<a\b([^>]*)>([\s\S]*?)<\/a>[\s\S]*?<\/\1>/gi;
    while ((match = headingAnchorRe.exec(html)) !== null) {
      if (pushArticle.count() >= limit) break;
      const href = extractAttr(match[2], 'href');
      const title = stripHtmlTags(match[3]);
      pushArticle({
        title,
        summary: title,
        url: sanitizeHttpUrl(href, baseOrigin),
        imageUrl: null,
        rawTime: '',
        categoryHint: '',
      });
    }
  }
}

/**
 * Parses HTML from a local Balasore news portal using Cheerio DOM traversal
 * (or built-in zero-dependency HTML fallback when cheerio is not installed)
 * and emits normalized articles conforming to SCRAPED_NEWS_SCHEMA.
 */
function scrapePortalHtmlWithCheerio(htmlText, {
  sourceId = 'balasore_portal',
  sourceName = 'Balasore News Portal',
  baseOrigin = 'https://odishatv.in',
  alwaysDistrictRelevant = false,
  reliabilityTier = 'TIER_1_BROADCAST',
  limit = 15,
  scrapedAtIso = new Date().toISOString(),
} = {}) {
  const html = String(htmlText || '');
  if (!html.trim()) return [];

  const results = [];
  const seenTitles = new Set();

  const cardSelectors = [
    'article',
    '.story-card',
    '.news-card',
    '.post',
    '.td_module_wrap',
    '.listing-item',
    '.category-post',
  ];

  const extractTimestampFromContainer = ($container) => {
    const timeEl = $container.find('time').first();
    if (timeEl.length) {
      const dtAttr = timeEl.attr('datetime') || timeEl.attr('data-time') || timeEl.text();
      if (normalizeText(dtAttr)) return dtAttr;
    }
    const metaDate = $container
      .find('.date, .timestamp, .post-date, .published-date, .entry-date, .time, [itemprop="datePublished"]')
      .first();
    if (metaDate.length) {
      return metaDate.attr('datetime') || metaDate.attr('content') || metaDate.text();
    }
    return '';
  };

  const extractCategoryHintFromContainer = ($container) => {
    const catEl = $container
      .find('.category, .cat-links, .badge, .tag, .post-category, [data-category]')
      .first();
    if (!catEl.length) return '';
    return normalizeText(catEl.attr('data-category') || catEl.text());
  };

  const resolveBestCategory = (title, summary, hintedCategory) => {
    const detected = classifyBalasoreNewsSection(title, summary);
    if (detected !== 'Local News') return detected;
    if (hintedCategory) {
      const hintClassified = classifyBalasoreNewsSection(hintedCategory, '');
      if (hintClassified !== 'Local News') return hintClassified;
    }
    return 'Local News';
  };

  const pushArticle = ({ title, summary, url, imageUrl, rawTime, categoryHint }) => {
    if (results.length >= limit) return;
    const cleanTitle = normalizeText(title);
    if (!cleanTitle || cleanTitle.length < 10) return;

    const cleanSummary = normalizeText(summary || cleanTitle).slice(0, 280) || cleanTitle;
    if (!alwaysDistrictRelevant && !BALASORE_DISTRICT_PATTERN.test(`${cleanTitle} ${cleanSummary}`)) {
      return;
    }

    const dedupeKey = cleanTitle.toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
    if (!dedupeKey || seenTitles.has(dedupeKey)) return;
    seenTitles.add(dedupeKey);

    const timestamp = parseTimestampToIso(rawTime, scrapedAtIso);
    const category = resolveBestCategory(cleanTitle, cleanSummary, categoryHint);
    const region = detectBalasoreBlock(cleanTitle, cleanSummary);
    const curationMeta = computeRegionalCurationMetadata({
      title: cleanTitle,
      summary: cleanSummary,
      source: sourceName,
      imageUrl: imageUrl || null,
      region,
      reliabilityTier,
    });

    results.push({
      id: buildScrapedArticleId(cleanTitle, sourceId),
      title: cleanTitle,
      summary: cleanSummary,
      category,
      timestamp,
      publishedAt: timestamp,
      source: sourceName,
      sourceId,
      url: url || '',
      imageUrl: imageUrl || null,
      region: curationMeta.region,
      isBreaking: curationMeta.isBreaking,
      reliabilityTier: curationMeta.reliabilityTier,
      curationScore: curationMeta.curationScore,
      ingestionMethod: 'CHEERIO_HTML_SCRAPER',
    });
  };
  pushArticle.count = () => results.length;

  if (!cheerio) {
    scrapePortalHtmlWithoutCheerio(html, { baseOrigin, limit, pushArticle });
    return results;
  }

  const $ = cheerio.load(html);

  // Pass 1: Structured article / card containers
  $(cardSelectors.join(', ')).each((_, el) => {
    if (results.length >= limit) return false;
    const $card = $(el);

    let $headingLink = $card.find('h1 a, h2 a, h3 a, h4 a, .headline a, .entry-title a').first();
    let rawTitle = $headingLink.text();
    let rawHref = $headingLink.attr('href');

    if (!normalizeText(rawTitle)) {
      const $anchorWrappingHeading = $card.find('a:has(h1, h2, h3, h4)').first();
      if ($anchorWrappingHeading.length) {
        rawHref = $anchorWrappingHeading.attr('href');
        rawTitle = $anchorWrappingHeading.find('h1, h2, h3, h4').first().text();
      }
    }

    if (!normalizeText(rawTitle)) {
      const $titleEl = $card.find('h1, h2, h3, h4, .headline, .entry-title').first();
      rawTitle = $titleEl.text();
      if (!rawHref) {
        rawHref = $card.find('a[href]').first().attr('href');
      }
    }

    const $summaryEl = $card.find('.summary, .excerpt, .story-summary, .entry-summary, p').first();
    const rawSummary = $summaryEl.text();
    const $img = $card.find('img').first();
    const rawImgSrc = $img.attr('data-src') || $img.attr('data-lazy-src') || $img.attr('src') || '';

    pushArticle({
      title: rawTitle,
      summary: rawSummary,
      url: sanitizeHttpUrl(rawHref, baseOrigin),
      imageUrl: sanitizeHttpUrl(rawImgSrc, baseOrigin) || null,
      rawTime: extractTimestampFromContainer($card),
      categoryHint: extractCategoryHintFromContainer($card),
    });
  });

  // Pass 2: Fallback heading links outside structured containers
  if (results.length < limit) {
    $('h2 a[href], h3 a[href]').each((_, el) => {
      if (results.length >= limit) return false;
      const $link = $(el);
      const $parent = $link.closest('div, li, section');
      pushArticle({
        title: $link.text(),
        summary: $parent.find('p').first().text() || $link.text(),
        url: sanitizeHttpUrl($link.attr('href'), baseOrigin),
        imageUrl: null,
        rawTime: extractTimestampFromContainer($parent),
        categoryHint: extractCategoryHintFromContainer($parent),
      });
    });
  }

  return results;
}

function normalizeToScrapedSchema(article) {
  const title = normalizeText(article.title);
  const summary = normalizeText(article.summary || title).slice(0, 280) || title;
  const category = article.category || classifyBalasoreNewsSection(title, summary);
  const timestamp = parseTimestampToIso(article.timestamp || article.publishedAt);
  return {
    id: article.id || buildScrapedArticleId(title, article.sourceId || 'portal'),
    title,
    summary,
    category,
    timestamp,
    publishedAt: timestamp,
    source: article.source || 'Balasore News Portal',
    sourceId: article.sourceId || 'balasore_portal',
    url: article.url || '',
    imageUrl: article.imageUrl || null,
    region: article.region || detectBalasoreBlock(title, summary),
    isBreaking: Boolean(article.isBreaking),
    ingestionMethod: article.ingestionMethod || 'CHEERIO_HTML_SCRAPER',
  };
}

function deduplicateScrapedArticles(articles) {
  const seen = new Set();
  const deduped = [];
  for (const item of articles) {
    if (!item || !item.title) continue;
    const key = item.title.toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim().slice(0, 72);
    if (!key || seen.has(key)) continue;
    seen.add(key);
    deduped.push(item);
  }
  deduped.sort((a, b) => (Date.parse(b.timestamp || '') || 0) - (Date.parse(a.timestamp || '') || 0));
  return deduped;
}

/**
 * Stateful Node.js + Cheerio portal scraper service with in-memory TTL cache
 * to keep portal scraping responsive and gentle on regional servers.
 */
function createCheerioBalasoreNewsService({
  fetchImpl = fetch,
  portals = BALASORE_PORTAL_SOURCES,
  cacheTtlMs = 15 * 60 * 1000,
  rssFallbackSources = null,
} = {}) {
  let cacheEntry = { data: null, expiresAt: 0 };

  async function scrapeAllPortals({ maxArticles = 30 } = {}) {
    const nowIso = new Date().toISOString();
    const collected = [];
    const portalStats = [];

    await Promise.all(
      portals.map(async (portal) => {
        try {
          const response = await fetchImpl(portal.url, {
            headers: {
              'User-Agent': 'Baleshwar360-CheerioScraper/1.0 (+Balasore News Portal Reader)',
              Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9',
            },
          });
          if (!response || !response.ok) {
            portalStats.push({
              id: portal.id,
              name: portal.name,
              url: portal.url,
              ok: false,
              status: response ? response.status : 0,
              count: 0,
            });
            return;
          }
          const html = await response.text();
          const parsed = scrapePortalHtmlWithCheerio(html, {
            sourceId: portal.id,
            sourceName: portal.name,
            baseOrigin: portal.baseOrigin,
            alwaysDistrictRelevant: Boolean(portal.alwaysDistrictRelevant),
            reliabilityTier: portal.reliabilityTier || 'TIER_1_BROADCAST',
            limit: 12,
            scrapedAtIso: nowIso,
          });
          collected.push(...parsed);
          portalStats.push({
            id: portal.id,
            name: portal.name,
            url: portal.url,
            ok: true,
            status: response.status || 200,
            count: parsed.length,
          });
        } catch (err) {
          portalStats.push({
            id: portal.id,
            name: portal.name,
            url: portal.url,
            ok: false,
            count: 0,
            error: err.message,
          });
        }
      })
    );

    // Optional RSS fallback only when HTML portals yield zero articles (e.g., temporary anti-bot throttling)
    if (collected.length === 0 && Array.isArray(rssFallbackSources) && rssFallbackSources.length > 0) {
      await Promise.all(
        rssFallbackSources.map(async (src) => {
          try {
            const res = await fetchImpl(src.url);
            if (!res || !res.ok) return;
            const xml = await res.text();
            const parsed = parseRssFeedXml(xml, {
              sourceId: src.id,
              defaultSourceName: src.name,
              alwaysDistrictRelevant: Boolean(src.alwaysDistrictRelevant),
              limit: 10,
            }).map((item) => normalizeToScrapedSchema({ ...item, ingestionMethod: 'RSS_FALLBACK' }));
            collected.push(...parsed);
          } catch (_) {}
        })
      );
    }

    const articles = deduplicateScrapedArticles(collected).slice(0, maxArticles);
    return {
      schema: SCRAPED_NEWS_SCHEMA,
      provider: 'Node.js Cheerio HTML Portal Scraper',
      categories: NEWS_SECTIONS,
      sectionCounts: summarizeSectionCounts(articles),
      portals: portalStats,
      count: articles.length,
      articles,
      scrapedAt: nowIso,
    };
  }

  async function fetchScrapedNews({
    category = 'ALL',
    q = '',
    limit = 30,
    forceRefresh = false,
  } = {}) {
    const now = Date.now();
    let payload;
    let cacheHit = false;

    if (!forceRefresh && cacheEntry.data && cacheEntry.expiresAt > now) {
      payload = cacheEntry.data;
      cacheHit = true;
    } else {
      const fresh = await scrapeAllPortals();
      if (fresh.articles.length > 0 || !cacheEntry.data) {
        cacheEntry = { data: fresh, expiresAt: now + cacheTtlMs };
        payload = fresh;
      } else {
        payload = cacheEntry.data;
        cacheHit = true;
      }
    }

    const safeLimit = Math.max(1, Math.min(100, Number(limit) || 30));
    const normalizedCat = normalizeNewsSectionKey(category);
    const filtered = filterNewsBySection(payload.articles, category, q).slice(0, safeLimit);

    return {
      schema: SCRAPED_NEWS_SCHEMA,
      provider: payload.provider,
      cacheHit,
      cacheTtlSeconds: Math.round(cacheTtlMs / 1000),
      category: normalizedCat,
      query: String(q || '').trim(),
      categories: NEWS_SECTIONS,
      sectionCounts: payload.sectionCounts,
      portals: payload.portals,
      totalCount: payload.articles.length,
      count: filtered.length,
      articles: filtered,
      scrapedAt: payload.scrapedAt,
    };
  }

  function clearCache() {
    cacheEntry = { data: null, expiresAt: 0 };
  }

  function getStatus() {
    return {
      provider: 'Node.js Cheerio HTML Portal Scraper',
      schema: SCRAPED_NEWS_SCHEMA.schemaName,
      portalsConfigured: portals.length,
      cachedArticlesCount: cacheEntry.data ? cacheEntry.data.articles.length : 0,
      cacheExpiresAt: cacheEntry.expiresAt ? new Date(cacheEntry.expiresAt).toISOString() : null,
      lastScrapedAt: cacheEntry.data ? cacheEntry.data.scrapedAt : null,
    };
  }

  return {
    fetchScrapedNews,
    clearCache,
    getStatus,
  };
}

module.exports = {
  SCRAPED_NEWS_SCHEMA,
  BALASORE_PORTAL_SOURCES,
  scrapePortalHtmlWithCheerio,
  normalizeToScrapedSchema,
  createCheerioBalasoreNewsService,
};
