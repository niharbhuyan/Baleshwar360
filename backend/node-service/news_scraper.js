'use strict';

const crypto = require('node:crypto');
const { URL } = require('node:url');

// Strictly allowlisted Odisha & Balasore regional news RSS and web listing endpoints (no untrusted user URLs)
const BALASORE_NEWS_SOURCES = Object.freeze([
  {
    id: 'google_news_balasore_rss',
    name: 'Google News Balasore',
    type: 'RSS',
    url: 'https://news.google.com/rss/search?q=Balasore+Odisha+OR+Baleshwar+OR+Chandipur&hl=en-IN&gl=IN&ceid=IN:en',
    alwaysDistrictRelevant: true,
    reliabilityTier: 'AGGREGATOR_VERIFIED',
    regionCoverage: 'BALASORE_DISTRICT',
  },
  {
    id: 'google_news_balasore_community_rss',
    name: 'Google News Balasore Community & Politics',
    type: 'RSS',
    url: 'https://news.google.com/rss/search?q=Balasore+(politics+OR+municipality+OR+community+OR+festival+OR+health)&hl=en-IN&gl=IN&ceid=IN:en',
    alwaysDistrictRelevant: true,
    reliabilityTier: 'AGGREGATOR_VERIFIED',
    regionCoverage: 'BALASORE_DISTRICT',
  },
  {
    id: 'sambad_odisha_rss',
    name: 'Sambad English',
    type: 'RSS',
    url: 'https://sambadenglish.com/feed/',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
    regionCoverage: 'NORTH_ODISHA_BALASORE',
  },
  {
    id: 'pragativadi_odisha_rss',
    name: 'Pragativadi Odisha',
    type: 'RSS',
    url: 'https://pragativadi.com/feed/',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
    regionCoverage: 'ODISHA_REGIONAL',
  },
  {
    id: 'orissapost_odisha_rss',
    name: 'OrissaPOST',
    type: 'RSS',
    url: 'https://www.orissapost.com/feed/',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
    regionCoverage: 'ODISHA_REGIONAL',
  },
  {
    id: 'odishabytes_odisha_rss',
    name: 'OdishaBytes',
    type: 'RSS',
    url: 'https://odishabytes.com/feed/',
    alwaysDistrictRelevant: false,
    reliabilityTier: 'TIER_1_REGIONAL_DAILY',
    regionCoverage: 'ODISHA_REGIONAL',
  },
  {
    id: 'odishatv_balasore_html',
    name: 'OdishaTV Balasore',
    type: 'HTML',
    url: 'https://odishatv.in/tag/balasore',
    baseOrigin: 'https://odishatv.in',
    alwaysDistrictRelevant: true,
    reliabilityTier: 'TIER_1_BROADCAST',
    regionCoverage: 'BALASORE_DISTRICT',
  },
  {
    id: 'kalingatv_balasore_html',
    name: 'KalingaTV Balasore',
    type: 'HTML',
    url: 'https://kalingatv.com/tag/balasore/',
    baseOrigin: 'https://kalingatv.com',
    alwaysDistrictRelevant: true,
    reliabilityTier: 'TIER_1_BROADCAST',
    regionCoverage: 'BALASORE_DISTRICT',
  },
]);

const ALLOWED_BALASORE_NEWS_HOSTS = new Set([
  'newsapi.org',
  'news.google.com',
  'sambadenglish.com',
  'www.sambadenglish.com',
  'pragativadi.com',
  'www.pragativadi.com',
  'orissapost.com',
  'www.orissapost.com',
  'odishabytes.com',
  'www.odishabytes.com',
  'odishatv.in',
  'www.odishatv.in',
  'kalingatv.com',
  'www.kalingatv.com',
  'dharitri.com',
  'www.dharitri.com',
]);

function assertAllowlistedNewsUrl(rawUrl) {
  const parsed = new URL(String(rawUrl || ''));
  if (parsed.protocol !== 'https:') {
    throw new Error(`Blocked non-HTTPS news source protocol: ${parsed.protocol}`);
  }
  const host = parsed.hostname.toLowerCase();
  if (!ALLOWED_BALASORE_NEWS_HOSTS.has(host)) {
    throw new Error(`Blocked non-allowlisted news source host: ${host}`);
  }
  return parsed.href;
}

function createFetchInit(headers, timeoutMs = 12000) {
  const init = { headers };
  if (typeof AbortSignal !== 'undefined' && typeof AbortSignal.timeout === 'function') {
    init.signal = AbortSignal.timeout(timeoutMs);
  }
  return init;
}

const BALASORE_DISTRICT_PATTERN =
  /\b(balasore|baleshwar|baleswar|chandipur|remuna|nilagiri|nilgiri|soro|jaleswar|bhograi|talasari|kuldiha|panchalingeswar|basta|simulia|bahanaga|khaira|oupada|balaramgadi|fakir\s+mohan|sahadevkhunta|subarnarekha|budhabalanga)\b/i;

const BALASORE_BLOCK_PATTERNS = Object.freeze([
  { region: 'CHANDIPUR', pattern: /\b(chandipur|balaramgadi|itr\s+chandipur|pxe\s+chandipur)\b/i },
  { region: 'REMUNA', pattern: /\b(remuna|khirachora|gopinath|balgopalpur|emami\s+jagannath)\b/i },
  { region: 'NILAGIRI', pattern: /\b(nilagiri|nilgiri|panchalingeswar|kuldiha|sajanagarh)\b/i },
  { region: 'BHOGRAI', pattern: /\b(bhograi|talasari|bichitrapur|bhusandeswar|chandaneswar|digha\s+border)\b/i },
  { region: 'JALESWAR', pattern: /\b(jaleswar|raibania|subarnarekha\s+bridge|laxmannath)\b/i },
  { region: 'SORO', pattern: /\b(soro|anantapur|simulia|markona)\b/i },
  { region: 'BASTA', pattern: /\b(basta|amarda|rupsa|langaleswar)\b/i },
  { region: 'BAHANAGA', pattern: /\b(bahanaga|gopalpur|khadipada)\b/i },
  { region: 'KHAIRA', pattern: /\b(khaira|kupari|oupada)\b/i },
  { region: 'BALASORE_TOWN', pattern: /\b(station\s+square|fm\s+college|fakir\s+mohan|sahadevkhunta|motiganj|remuna\s+golei|itipur|municipality)\b/i },
]);

const BREAKING_URGENCY_PATTERN =
  /\b(breaking|red\s+alert|orange\s+alert|cyclone|flood\s+warning|evacuation|emergency|high\s+alert|heavy\s+rainfall\s+warning|danger\s+mark|landfall|rescue\s+operation)\b/i;

const NEWS_SECTIONS = Object.freeze([
  'Local News',
  'Politics',
  'Events',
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
 * Detects the most specific Balasore block or sub-region mentioned in an article.
 */
function detectBalasoreBlock(title = '', summary = '') {
  const combined = `${title || ''} ${summary || ''}`;
  for (const entry of BALASORE_BLOCK_PATTERNS) {
    if (entry.pattern.test(combined)) {
      return entry.region;
    }
  }
  return 'BALASORE_DISTRICT';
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
  if (/\b(events?|exhibition|expo|book\s+fair|trade\s+fair|job\s+fair|science\s+fair|cultural\s+(?:program|programme|fest|night|evening|show)|concert|seminar|workshop|summit|conference|carnival|utsav|mahotsav|mela|puja\s+pandal|ratha\s+yatra|boita\s+bandana|raja\s+parba|literary\s+fest)\b/i.test(combined)) {
    return 'Events';
  }
  if (/\b(chandipur|temple|tourism|tourist|kuldiha|talasari|panchalingeswar|heritage|beach|festival|sanctuary)\b/i.test(combined)) {
    return 'Tourism';
  }
  return 'Local News';
}

/**
 * Computes regional curation metadata (breaking flag, block tag, reliability tier, priority & curation score).
 */
function computeRegionalCurationMetadata(article = {}) {
  const title = String(article.title || '').trim();
  const summary = String(article.summary || title).trim();
  const combined = `${title} ${summary}`;
  const region = article.region && article.region !== 'BALASORE_DISTRICT'
    ? article.region
    : detectBalasoreBlock(title, summary);
  const isBreaking = Boolean(article.isBreaking) || BREAKING_URGENCY_PATTERN.test(combined);
  const reliabilityTier = article.reliabilityTier || (
    /sambad|pragativadi|orissapost|odishabytes|dharitri/i.test(article.source || '')
      ? 'TIER_1_REGIONAL_DAILY'
      : /odishatv|otv|kalingatv|kanak/i.test(article.source || '')
      ? 'TIER_1_BROADCAST'
      : 'AGGREGATOR_VERIFIED'
  );

  let score = 58;
  if (BALASORE_DISTRICT_PATTERN.test(combined)) score += 14;
  if (region !== 'BALASORE_DISTRICT') score += 8;
  if (reliabilityTier === 'TIER_1_REGIONAL_DAILY' || reliabilityTier === 'TIER_1_BROADCAST') score += 10;
  if (summary.length >= 60 && summary.toLowerCase() !== title.toLowerCase()) score += 5;
  if (article.imageUrl) score += 3;
  if (isBreaking) score += 12;

  const curationScore = Math.max(40, Math.min(100, score));
  const priorityScore = Number.isFinite(Number(article.priorityScore))
    ? Math.max(Number(article.priorityScore), curationScore)
    : curationScore;

  return {
    region,
    isBreaking,
    reliabilityTier,
    curationScore,
    priorityScore,
    isCurated: true,
  };
}

/**
 * Curates, deduplicates, scores, and ranks regional Balasore news articles for MongoDB storage.
 */
function curateRegionalBalasoreNews(articles = [], { minCurationScore = 50, maxArticles = 30 } = {}) {
  const deduped = deduplicateArticles(articles);
  const curated = [];

  for (const raw of deduped) {
    if (!raw || !raw.title) continue;
    const meta = computeRegionalCurationMetadata(raw);
    if (meta.curationScore < minCurationScore) continue;
    curated.push({
      ...raw,
      category: raw.category || classifyBalasoreNewsSection(raw.title, raw.summary),
      region: meta.region,
      isBreaking: meta.isBreaking,
      reliabilityTier: meta.reliabilityTier,
      curationScore: meta.curationScore,
      priorityScore: meta.priorityScore,
      isCurated: true,
    });
  }

  curated.sort((a, b) => {
    if (a.isBreaking !== b.isBreaking) return a.isBreaking ? -1 : 1;
    if (b.curationScore !== a.curationScore) return b.curationScore - a.curationScore;
    return (Date.parse(b.publishedAt || '') || 0) - (Date.parse(a.publishedAt || '') || 0);
  });

  return curated.slice(0, maxArticles);
}

function normalizeNewsSectionKey(categoryParam) {
  const raw = String(categoryParam || 'ALL').trim().toUpperCase();
  if (!raw || raw === 'ALL') return 'ALL';
  if (raw === 'LOCAL' || raw === 'LOCAL NEWS' || raw === 'LOCAL_NEWS') return 'LOCAL';
  if (raw === 'COMMUNITY' || raw === 'COMMUNITY UPDATES' || raw === 'COMMUNITY_UPDATES') return 'COMMUNITY';
  if (raw === 'EVENTS' || raw === 'EVENT' || raw === 'LOCAL EVENTS' || raw === 'LOCAL_EVENTS') return 'EVENTS';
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
    const hay = `${art.title || ''} ${art.summary || ''} ${art.source || ''} ${art.category || ''} ${art.region || ''}`.toLowerCase();
    return hay.includes(q);
  });
}

function buildArticleId(title, sourceId) {
  const hash = crypto.createHash('sha1').update(`${sourceId}:${title}`).digest('hex').slice(0, 12);
  return `news_${hash}`;
}

/**
 * Parses standard RSS 2.0 or Atom XML feeds into normalized, curated Balasore news items.
 */
function parseRssFeedXml(xmlText, {
  sourceId = 'rss',
  defaultSourceName = 'Balasore RSS',
  alwaysDistrictRelevant = true,
  reliabilityTier = 'AGGREGATOR_VERIFIED',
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
    const mediaThumbMatch =
      block.match(/<media:(?:thumbnail|content)[^>]+url=["']([^"']+)["'][^>]*\/?>/i) ||
      block.match(/<enclosure[^>]+url=["']([^"']+)["'][^>]+type=["']image\/[^"']+["'][^>]*\/?>/i);

    const title = decodeEntitiesAndStripHtml(titleMatch ? titleMatch[1] : '');
    if (!title || title.length < 8) continue;

    const summary = decodeEntitiesAndStripHtml(descMatch ? descMatch[1] : title).slice(0, 240);
    if (!alwaysDistrictRelevant && !BALASORE_DISTRICT_PATTERN.test(`${title} ${summary}`)) {
      continue;
    }

    const rawLink = linkHrefMatch ? linkHrefMatch[1] : (linkTagMatch ? linkTagMatch[1] : '');
    const url = sanitizeArticleUrl(decodeEntitiesAndStripHtml(rawLink));
    const imageUrl = mediaThumbMatch ? sanitizeArticleUrl(mediaThumbMatch[1]) || null : null;
    const sourceName = decodeEntitiesAndStripHtml(sourceMatch ? sourceMatch[1] : defaultSourceName) || defaultSourceName;
    const publishedRaw = pubDateMatch ? decodeEntitiesAndStripHtml(pubDateMatch[1]) : '';
    const parsedTime = publishedRaw ? Date.parse(publishedRaw) : NaN;
    const publishedAt = Number.isFinite(parsedTime) ? new Date(parsedTime).toISOString() : new Date().toISOString();

    const baseItem = {
      id: buildArticleId(title, sourceId),
      title,
      summary: summary || title,
      source: sourceName,
      sourceId,
      url,
      imageUrl,
      publishedAt,
      category: classifyBalasoreNewsSection(title, summary),
      ingestionMethod: 'RSS',
      reliabilityTier,
    };
    const curationMeta = computeRegionalCurationMetadata(baseItem);

    items.push({
      ...baseItem,
      ...curationMeta,
    });
  }

  return items;
}

/**
 * Lightweight HTML web scraper for Odisha/Balasore news listing pages.
 * Extracts structured headlines, links, timestamps, images, and snippets from <article>
 * or heading-link blocks without executing any scripts or unsafe DOM sinks.
 */
function scrapeBalasoreHtmlHeadlines(htmlText, {
  sourceId = 'html_scraper',
  sourceName = 'Odisha Web News',
  baseOrigin = 'https://odishatv.in',
  alwaysDistrictRelevant = false,
  reliabilityTier = 'TIER_1_BROADCAST',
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

    const imgMatch = block.match(/<img\b[^>]+(?:data-src|src)=["']([^"']+)["'][^>]*>/i);
    const imageUrl = imgMatch ? sanitizeArticleUrl(imgMatch[1], baseOrigin) || null : null;

    const timeMatch = block.match(/<time[^>]*datetime=["']([^"']+)["'][^>]*>/i) || block.match(/<time[^>]*>([\s\S]*?)<\/time>/i);
    const parsedTime = timeMatch ? Date.parse(decodeEntitiesAndStripHtml(timeMatch[1])) : NaN;
    const publishedAt = Number.isFinite(parsedTime) ? new Date(parsedTime).toISOString() : new Date().toISOString();

    const baseItem = {
      id: buildArticleId(title, sourceId),
      title,
      summary: summary || title,
      source: sourceName,
      sourceId,
      url,
      imageUrl,
      publishedAt,
      category: classifyBalasoreNewsSection(title, summary),
      ingestionMethod: 'WEB_SCRAPER',
      reliabilityTier,
    };
    const curationMeta = computeRegionalCurationMetadata(baseItem);

    results.push({
      ...baseItem,
      ...curationMeta,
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

      const baseItem = {
        id: buildArticleId(title, sourceId),
        title,
        summary: title,
        source: sourceName,
        sourceId,
        url,
        imageUrl: null,
        publishedAt: new Date().toISOString(),
        category: classifyBalasoreNewsSection(title, title),
        ingestionMethod: 'WEB_SCRAPER',
        reliabilityTier,
      };
      const curationMeta = computeRegionalCurationMetadata(baseItem);

      results.push({
        ...baseItem,
        ...curationMeta,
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
    EVENTS: 0,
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
 * Aggregates and curates real-time Balasore, Odisha news from NewsAPI (if key configured),
 * multi-source regional Odisha RSS feeds, and allowlisted Odisha web pages.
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
      const url = assertAllowlistedNewsUrl(
        'https://newsapi.org/v2/everything?q=Balasore+OR+Baleshwar+OR+Chandipur&language=en&sortBy=publishedAt&pageSize=12'
      );
      const res = await fetchImpl(
        url,
        createFetchInit({ 'X-Api-Key': newsApiKey, 'User-Agent': 'Baleshwar360-NodeService/1.0' })
      );
      if (res && res.ok) {
        const json = await res.json();
        const mapped = (json.articles || []).map((a) => {
          const title = decodeEntitiesAndStripHtml(a.title || '');
          const summary = decodeEntitiesAndStripHtml(a.description || title).slice(0, 240);
          const baseItem = {
            id: buildArticleId(title || 'update', 'newsapi'),
            title,
            summary: summary || title,
            source: a.source?.name || 'NewsAPI',
            sourceId: 'newsapi',
            url: sanitizeArticleUrl(a.url),
            imageUrl: sanitizeArticleUrl(a.urlToImage) || null,
            publishedAt: a.publishedAt || new Date().toISOString(),
            category: classifyBalasoreNewsSection(title, summary),
            ingestionMethod: 'NEWS_API',
          };
          return {
            ...baseItem,
            ...computeRegionalCurationMetadata(baseItem),
          };
        }).filter((a) => a.title);
        collected.push(...mapped);
        activeProviders.push('NewsAPI');
        sourceStats.push({ id: 'newsapi', name: 'NewsAPI.org', method: 'NEWS_API', count: mapped.length, ok: true });
      }
    } catch (err) {
      sourceStats.push({ id: 'newsapi', name: 'NewsAPI.org', method: 'NEWS_API', count: 0, ok: false, error: err.message });
    }
  }

  // Parallel RSS + HTML scraping from allowlisted Balasore/Odisha regional sources
  await Promise.all(
    sources.map(async (src) => {
      try {
        const safeUrl = assertAllowlistedNewsUrl(src.url);
        const res = await fetchImpl(
          safeUrl,
          createFetchInit({
            'User-Agent': 'Baleshwar360-NodeService/1.0 (+Balasore District Aggregator)',
            Accept: src.type === 'RSS' ? 'application/rss+xml, application/xml, text/xml' : 'text/html',
          })
        );
        if (!res || !res.ok) {
          sourceStats.push({
            id: src.id,
            name: src.name,
            method: src.type,
            reliabilityTier: src.reliabilityTier || 'AGGREGATOR_VERIFIED',
            count: 0,
            ok: false,
            status: res ? res.status : 0,
          });
          return;
        }
        const body = await res.text();
        const parsed = src.type === 'HTML'
          ? scrapeBalasoreHtmlHeadlines(body, {
              sourceId: src.id,
              sourceName: src.name,
              baseOrigin: src.baseOrigin,
              alwaysDistrictRelevant: src.alwaysDistrictRelevant,
              reliabilityTier: src.reliabilityTier,
              limit: 10,
            })
          : parseRssFeedXml(body, {
              sourceId: src.id,
              defaultSourceName: src.name,
              alwaysDistrictRelevant: src.alwaysDistrictRelevant,
              reliabilityTier: src.reliabilityTier,
              limit: 12,
            });
        if (parsed.length > 0) {
          collected.push(...parsed);
          if (!activeProviders.includes(src.type === 'HTML' ? 'Web Scraper' : 'RSS')) {
            activeProviders.push(src.type === 'HTML' ? 'Web Scraper' : 'RSS');
          }
        }
        sourceStats.push({
          id: src.id,
          name: src.name,
          method: src.type,
          reliabilityTier: src.reliabilityTier || 'AGGREGATOR_VERIFIED',
          count: parsed.length,
          ok: true,
        });
      } catch (err) {
        sourceStats.push({
          id: src.id,
          name: src.name,
          method: src.type,
          reliabilityTier: src.reliabilityTier || 'AGGREGATOR_VERIFIED',
          count: 0,
          ok: false,
          error: err.message,
        });
      }
    })
  );

  if (collected.length === 0 && sourceStats.every((s) => !s.ok)) {
    throw new Error('All Balasore news RSS and web sources temporarily unavailable');
  }

  const articles = curateRegionalBalasoreNews(collected, { maxArticles });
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
  BALASORE_DISTRICT_PATTERN,
  NEWS_SECTIONS,
  decodeEntitiesAndStripHtml,
  detectBalasoreBlock,
  classifyBalasoreNewsSection,
  computeRegionalCurationMetadata,
  curateRegionalBalasoreNews,
  normalizeNewsSectionKey,
  filterNewsBySection,
  parseRssFeedXml,
  scrapeBalasoreHtmlHeadlines,
  summarizeSectionCounts,
  aggregateBalasoreRealTimeNews,
};
