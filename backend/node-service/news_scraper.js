'use strict';

const crypto = require('node:crypto');
const { URL } = require('node:url');

// Strictly allowlisted Odisha & Balasore news RSS and web listing endpoints (no untrusted user URLs)
const BALASORE_NEWS_SOURCES = Object.freeze([
  {
    id: 'google_news_balasore_rss',
    name: 'Google News Balasore',
    type: 'RSS',
    url: 'https://news.google.com/rss/search?q=Balasore+Odisha+OR+Baleshwar+OR+Chandipur&hl=en-IN&gl=IN&ceid=IN:en',
    alwaysDistrictRelevant: true,
  },
  {
    id: 'google_news_balasore_community_rss',
    name: 'Google News Balasore Community & Politics',
    type: 'RSS',
    url: 'https://news.google.com/rss/search?q=Balasore+(politics+OR+municipality+OR+community+OR+festival+OR+health)&hl=en-IN&gl=IN&ceid=IN:en',
    alwaysDistrictRelevant: true,
  },
  {
    id: 'sambad_odisha_rss',
    name: 'Sambad English',
    type: 'RSS',
    url: 'https://sambadenglish.com/feed/',
    alwaysDistrictRelevant: false,
  },
  {
    id: 'odishatv_balasore_html',
    name: 'OdishaTV Balasore',
    type: 'HTML',
    url: 'https://odishatv.in/tag/balasore',
    baseOrigin: 'https://odishatv.in',
    alwaysDistrictRelevant: true,
  },
]);

const BALASORE_DISTRICT_PATTERN =
  /\b(balasore|baleshwar|baleswar|chandipur|remuna|nilagiri|nilgiri|soro|jaleswar|bhograi|talasari|kuldiha|panchalingeswar|basta|simulia|bahanaga|khaira|oupada|balaramgadi|fakir\s+mohan|sahadevkhunta)\b/i;

const NEWS_SECTIONS = Object.freeze([
  'Local News',
  'Politics',
  'Community Updates',
  'Weather',
  'Sports',
  'Tourism',
]);

function decodeEntitiesAndStripHtml(text) {
  return String(text || '')
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1')
    .replace(/<script[\s\S]*?<\/script>/gi, ' ')
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#0*39;|&#x27;|&apos;/gi, "'")
    .replace(/&nbsp;/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function sanitizeArticleUrl(rawUrl, baseOrigin = '') {
  try {
    const parsed = baseOrigin ? new URL(String(rawUrl || ''), baseOrigin) : new URL(String(rawUrl || ''));
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return parsed.href;
    }
  } catch (_) {}
  return '';
}

/**
 * Categorizes Balasore headlines & snippets into clean sections:
 * Local News, Politics, Community Updates, Weather, Sports, Tourism.
 */
function classifyBalasoreNewsSection(title, summary = '') {
  const combined = `${title || ''} ${summary || ''}`;

  if (/\b(cyclone|rain|rainfall|weather|tide|flood|heatwave|monsoon|imd|forecast|storm|thunderstorm|squall|lightning|waterlogging)\b/i.test(combined)) {
    return 'Weather';
  }
  if (/\b(election|mla|mp|minister|assembly|parliament|bjd|bjp|congress|politics|political|cabinet|voting|voter|campaign|opposition|chief minister|party|panchayat\s+poll|by-poll)\b/i.test(combined)) {
    return 'Politics';
  }
  if (/\b(cricket|football|hockey|athletics|stadium|tournament|championship|sports?|olympics?|medal|marathon|badminton|match|league|kabaddi)\b/i.test(combined)) {
    return 'Sports';
  }
  if (/\b(community|blood\s+donation|health\s+camp|vaccination|ngo|volunteer|shg|self[-\s]help|farmers?\s+meet|school|college|university|student|exam|scholarship|power\s+outage|water\s+supply|cleanliness\s+drive|swachh|civic\s+drive|public\s+notice|awareness\s+camp|welfare|plantation)\b/i.test(combined)) {
    return 'Community Updates';
  }
  if (/\b(chandipur|temple|tourism|tourist|kuldiha|talasari|panchalingeswar|heritage|beach|festival|mahotsav|sanctuary|mela)\b/i.test(combined)) {
    return 'Tourism';
  }
  return 'Local News';
}

function normalizeNewsSectionKey(categoryParam) {
  const raw = String(categoryParam || 'ALL').trim().toUpperCase();
  if (!raw || raw === 'ALL') return 'ALL';
  if (raw === 'LOCAL' || raw === 'LOCAL NEWS' || raw === 'LOCAL_NEWS') return 'LOCAL';
  if (raw === 'COMMUNITY' || raw === 'COMMUNITY UPDATES' || raw === 'COMMUNITY_UPDATES') return 'COMMUNITY';
  if (raw === 'POLITICS') return 'POLITICS';
  if (raw === 'WEATHER') return 'WEATHER';
  if (raw === 'SPORTS') return 'SPORTS';
  if (raw === 'TOURISM') return 'TOURISM';
  return raw;
}

function filterNewsBySection(articles, categoryParam, queryParam = '') {
  const list = Array.isArray(articles) ? articles : [];
  const target = normalizeNewsSectionKey(categoryParam);
  const q = String(queryParam || '').trim().toLowerCase();

  return list.filter((art) => {
    if (target !== 'ALL') {
      const artKey = normalizeNewsSectionKey(art && art.category ? art.category : 'Local News');
      if (artKey !== target) return false;
    }
    if (!q) return true;
    const hay = `${art.title || ''} ${art.summary || ''} ${art.source || ''} ${art.category || ''}`.toLowerCase();
    return hay.includes(q);
  });
}

function buildArticleId(title, sourceId) {
  const hash = crypto.createHash('sha1').update(`${sourceId}:${title}`).digest('hex').slice(0, 12);
  return `news_${hash}`;
}

/**
 * Parses standard RSS 2.0 or Atom XML feeds into normalized Balasore news items.
 */
function parseRssFeedXml(xmlText, {
  sourceId = 'rss',
  defaultSourceName = 'Balasore RSS',
  alwaysDistrictRelevant = true,
  limit = 15,
} = {}) {
  const items = [];
  const rawXml = String(xmlText || '');
  const entryRegex = /<(item|entry)\b[^>]*>([\s\S]*?)<\/\1>/gi;
  let match;

  while ((match = entryRegex.exec(rawXml)) !== null && items.length < limit) {
    const block = match[2];
    const titleMatch = block.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
    const linkHrefMatch = block.match(/<link[^>]+href=["']([^"']+)["'][^>]*\/?>/i);
    const linkTagMatch = block.match(/<link[^>]*>([\s\S]*?)<\/link>/i);
    const pubDateMatch = block.match(/<(?:pubDate|published|updated)[^>]*>([\s\S]*?)<\/(?:pubDate|published|updated)>/i);
    const sourceMatch = block.match(/<source[^>]*>([\s\S]*?)<\/source>/i);
    const descMatch = block.match(/<(?:description|summary|content:encoded)[^>]*>([\s\S]*?)<\/(?:description|summary|content:encoded)>/i);

    const title = decodeEntitiesAndStripHtml(titleMatch ? titleMatch[1] : '');
    if (!title || title.length < 8) continue;

    const summary = decodeEntitiesAndStripHtml(descMatch ? descMatch[1] : title).slice(0, 240);
    if (!alwaysDistrictRelevant && !BALASORE_DISTRICT_PATTERN.test(`${title} ${summary}`)) {
      continue;
    }

    const rawLink = linkHrefMatch ? linkHrefMatch[1] : (linkTagMatch ? linkTagMatch[1] : '');
    const url = sanitizeArticleUrl(decodeEntitiesAndStripHtml(rawLink));
    const sourceName = decodeEntitiesAndStripHtml(sourceMatch ? sourceMatch[1] : defaultSourceName) || defaultSourceName;
    const publishedRaw = pubDateMatch ? decodeEntitiesAndStripHtml(pubDateMatch[1]) : '';
    const parsedTime = publishedRaw ? Date.parse(publishedRaw) : NaN;
    const publishedAt = Number.isFinite(parsedTime) ? new Date(parsedTime).toISOString() : new Date().toISOString();

    items.push({
      id: buildArticleId(title, sourceId),
      title,
      summary: summary || title,
      source: sourceName,
      url,
      publishedAt,
      category: classifyBalasoreNewsSection(title, summary),
      ingestionMethod: 'RSS',
    });
  }

  return items;
}

/**
 * Lightweight HTML web scraper for Odisha/Balasore news listing pages.
 * Extracts structured headlines, links, timestamps, and snippets from <article>
 * or heading-link blocks without executing any scripts or unsafe DOM sinks.
 */
function scrapeBalasoreHtmlHeadlines(htmlText, {
  sourceId = 'html_scraper',
  sourceName = 'Odisha Web News',
  baseOrigin = 'https://odishatv.in',
  alwaysDistrictRelevant = false,
  limit = 12,
} = {}) {
  const html = String(htmlText || '');
  const results = [];
  const seenTitles = new Set();

  // Pass 1: Structured <article> blocks
  const articleRegex = /<article\b[^>]*>([\s\S]*?)<\/article>/gi;
  let artMatch;
  while ((artMatch = articleRegex.exec(html)) !== null && results.length < limit) {
    const block = artMatch[1];
    const headingLink =
      block.match(/<h[1-4][^>]*>[\s\S]*?<a\b[^>]*href=["']([^"']+)["'][^>]*>([\s\S]*?)<\/a>[\s\S]*?<\/h[1-4]>/i) ||
      block.match(/<a\b[^>]*href=["']([^"']+)["'][^>]*>[\s\S]*?<h[1-4][^>]*>([\s\S]*?)<\/h[1-4]>[\s\S]*?<\/a>/i);
    if (!headingLink) continue;

    const url = sanitizeArticleUrl(headingLink[1], baseOrigin);
    const title = decodeEntitiesAndStripHtml(headingLink[2]);
    if (!title || title.length < 12) continue;

    const pMatch = block.match(/<p[^>]*>([\s\S]*?)<\/p>/i);
    const summary = decodeEntitiesAndStripHtml(pMatch ? pMatch[1] : title).slice(0, 240);
    if (!alwaysDistrictRelevant && !BALASORE_DISTRICT_PATTERN.test(`${title} ${summary}`)) continue;

    const norm = title.toLowerCase();
    if (seenTitles.has(norm)) continue;
    seenTitles.add(norm);

    const timeMatch = block.match(/<time[^>]*datetime=["']([^"']+)["'][^>]*>/i) || block.match(/<time[^>]*>([\s\S]*?)<\/time>/i);
    const parsedTime = timeMatch ? Date.parse(decodeEntitiesAndStripHtml(timeMatch[1])) : NaN;
    const publishedAt = Number.isFinite(parsedTime) ? new Date(parsedTime).toISOString() : new Date().toISOString();

    results.push({
      id: buildArticleId(title, sourceId),
      title,
      summary: summary || title,
      source: sourceName,
      url,
      publishedAt,
      category: classifyBalasoreNewsSection(title, summary),
      ingestionMethod: 'WEB_SCRAPER',
    });
  }

  // Pass 2: Fallback heading anchors outside <article> tags if needed
  if (results.length < limit) {
    const headingRegex = /<h[2-3][^>]*>[\s\S]*?<a\b[^>]*href=["']([^"']+)["'][^>]*>([\s\S]*?)<\/a>[\s\S]*?<\/h[2-3]>/gi;
    let hMatch;
    while ((hMatch = headingRegex.exec(html)) !== null && results.length < limit) {
      const url = sanitizeArticleUrl(hMatch[1], baseOrigin);
      const title = decodeEntitiesAndStripHtml(hMatch[2]);
      if (!title || title.length < 15) continue;
      if (!alwaysDistrictRelevant && !BALASORE_DISTRICT_PATTERN.test(title)) continue;
      const norm = title.toLowerCase();
      if (seenTitles.has(norm)) continue;
      seenTitles.add(norm);

      results.push({
        id: buildArticleId(title, sourceId),
        title,
        summary: title,
        source: sourceName,
        url,
        publishedAt: new Date().toISOString(),
        category: classifyBalasoreNewsSection(title, title),
        ingestionMethod: 'WEB_SCRAPER',
      });
    }
  }

  return results;
}

function deduplicateArticles(articles) {
  const seen = new Set();
  const deduped = [];
  for (const art of articles) {
    if (!art || !art.title) continue;
    const key = art.title
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, ' ')
      .trim()
      .slice(0, 72);
    if (!key || seen.has(key)) continue;
    seen.add(key);
    deduped.push(art);
  }
  deduped.sort((a, b) => (Date.parse(b.publishedAt || '') || 0) - (Date.parse(a.publishedAt || '') || 0));
  return deduped;
}

function summarizeSectionCounts(articles) {
  const counts = {
    ALL: articles.length,
    LOCAL: 0,
    POLITICS: 0,
    COMMUNITY: 0,
    WEATHER: 0,
    SPORTS: 0,
    TOURISM: 0,
  };
  for (const art of articles) {
    const k = normalizeNewsSectionKey(art.category);
    if (Object.prototype.hasOwnProperty.call(counts, k)) {
      counts[k] += 1;
    } else {
      counts.LOCAL += 1;
    }
  }
  return counts;
}

/**
 * Aggregates real-time Balasore, Odisha news from NewsAPI (if key configured),
 * multi-source RSS feeds, and allowlisted Odisha web pages.
 */
async function aggregateBalasoreRealTimeNews({
  fetchImpl = fetch,
  newsApiKey = (process.env.NEWS_API_KEY || '').trim(),
  sources = BALASORE_NEWS_SOURCES,
  maxArticles = 24,
} = {}) {
  const collected = [];
  const activeProviders = [];
  const sourceStats = [];

  // Optional NewsAPI source when configured via Secrets
  if (newsApiKey && newsApiKey !== 'YOUR_NEWS_API_KEY') {
    try {
      const url =
        'https://newsapi.org/v2/everything?q=Balasore+OR+Baleshwar+OR+Chandipur&language=en&sortBy=publishedAt&pageSize=12';
      const res = await fetchImpl(url, {
        headers: { 'X-Api-Key': newsApiKey, 'User-Agent': 'Baleshwar360-NodeService/1.0' },
      });
      if (res && res.ok) {
        const json = await res.json();
        const mapped = (json.articles || []).map((a) => {
          const title = decodeEntitiesAndStripHtml(a.title || '');
          const summary = decodeEntitiesAndStripHtml(a.description || title).slice(0, 240);
          return {
            id: buildArticleId(title || 'update', 'newsapi'),
            title,
            summary: summary || title,
            source: a.source?.name || 'NewsAPI',
            url: sanitizeArticleUrl(a.url),
            publishedAt: a.publishedAt || new Date().toISOString(),
            category: classifyBalasoreNewsSection(title, summary),
            ingestionMethod: 'NEWS_API',
          };
        }).filter((a) => a.title);
        collected.push(...mapped);
        activeProviders.push('NewsAPI');
        sourceStats.push({ id: 'newsapi', method: 'NEWS_API', count: mapped.length, ok: true });
      }
    } catch (err) {
      sourceStats.push({ id: 'newsapi', method: 'NEWS_API', count: 0, ok: false, error: err.message });
    }
  }

  // Parallel RSS + HTML scraping from allowlisted Balasore/Odisha sources
  await Promise.all(
    sources.map(async (src) => {
      try {
        const res = await fetchImpl(src.url, {
          headers: {
            'User-Agent': 'Baleshwar360-NodeService/1.0 (+Balasore District Aggregator)',
            Accept: src.type === 'RSS' ? 'application/rss+xml, application/xml, text/xml' : 'text/html',
          },
        });
        if (!res || !res.ok) {
          sourceStats.push({ id: src.id, method: src.type, count: 0, ok: false, status: res ? res.status : 0 });
          return;
        }
        const body = await res.text();
        const parsed = src.type === 'HTML'
          ? scrapeBalasoreHtmlHeadlines(body, {
              sourceId: src.id,
              sourceName: src.name,
              baseOrigin: src.baseOrigin,
              alwaysDistrictRelevant: src.alwaysDistrictRelevant,
              limit: 10,
            })
          : parseRssFeedXml(body, {
              sourceId: src.id,
              defaultSourceName: src.name,
              alwaysDistrictRelevant: src.alwaysDistrictRelevant,
              limit: 12,
            });
        if (parsed.length > 0) {
          collected.push(...parsed);
          if (!activeProviders.includes(src.type === 'HTML' ? 'Web Scraper' : 'RSS')) {
            activeProviders.push(src.type === 'HTML' ? 'Web Scraper' : 'RSS');
          }
        }
        sourceStats.push({ id: src.id, method: src.type, count: parsed.length, ok: true });
      } catch (err) {
        sourceStats.push({ id: src.id, method: src.type, count: 0, ok: false, error: err.message });
      }
    })
  );

  if (collected.length === 0 && sourceStats.every((s) => !s.ok)) {
    throw new Error('All Balasore news RSS and web sources temporarily unavailable');
  }

  const articles = deduplicateArticles(collected).slice(0, maxArticles);
  return {
    provider: activeProviders.length ? activeProviders.join(' + ') : 'Balasore RSS & Web Scraper',
    sections: NEWS_SECTIONS,
    sectionCounts: summarizeSectionCounts(articles),
    sources: sourceStats,
    count: articles.length,
    articles,
    fetchedAt: new Date().toISOString(),
  };
}

module.exports = {
  BALASORE_NEWS_SOURCES,
  NEWS_SECTIONS,
  decodeEntitiesAndStripHtml,
  classifyBalasoreNewsSection,
  normalizeNewsSectionKey,
  filterNewsBySection,
  parseRssFeedXml,
  scrapeBalasoreHtmlHeadlines,
  summarizeSectionCounts,
  aggregateBalasoreRealTimeNews,
};
