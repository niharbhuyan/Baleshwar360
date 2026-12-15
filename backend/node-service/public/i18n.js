(function initBaleshwarI18n() {
  'use strict';

  const DICTIONARY = {
    en: {
      appTitle: 'Baleshwar 360 — Live District Dashboard',
      appSubtitle: 'Real-Time Balasore Weather, Chandipur Tides, News, Civic Eye & Smart Explorer',
      refreshBtn: 'Refresh Live Feed',
      navWeather: 'Weather & Tides',
      navNews: 'News',
      navMap: 'Tourism Map',
      navRadar: 'Nearby Radar',
      navItinerary: 'Day-Trip',
      navCivic: 'Civic Eye',
      navTransit: 'Transit & SOS',
      navEvents: 'Events & Haats',
      weatherTitle: 'Balasore Live Weather',
      tidesTitle: 'Chandipur Vanishing Sea — 48-Hour Tidal Timeline',
      walkPlannerTitle: 'Chandipur Seabed Walk Planner & 30-Min Alert',
      enableTideAlert: 'Enable 30-Min Low-Tide Alert',
      tideAlertEnabled: '30-Min Low-Tide Alert Active',
      newsTitle: 'Balasore Real-Time News',
      tourismTitle: 'Balasore Tourist Locations — Searchable Map',
      radarTitle: "What's Around Me — Balasore Nearby Radar",
      useMyGps: 'Use My GPS',
      itineraryTitle: 'Smart Balasore Day-Trip Itinerary Builder',
      civicTitle: 'Civic Eye — Community Photo Reports & Resolution Tracker',
      reportIssueBtn: '+ Report Issue',
      transitTitle: 'Balasore Transit (BLS Trains & Local Buses) & Emergency Directory',
      offlineReadyBadge: 'Offline Cached Ready',
      eventsTitle: 'Balasore Festivals, Melas & Weekly Haat Calendar',
      addToCalendar: 'Add to Calendar (.ics)',
      focusOnMap: 'Show on Map',
      directions: 'Directions ↗',
      callNow: 'Call',
      statusReported: 'Reported',
      statusInProgress: 'In Progress',
      statusResolved: 'Resolved',
      distanceFilterLabel: 'From Balasore:',
      distanceAny: 'Any',
      weatherDetailsTitle: 'Weather Details',
      humidityLabel: 'Relative Humidity',
      windDirectionLabel: 'Wind Direction & Speed',
      sevenDayForecastTitle: '7-Day Forecast',
      weatherPushTitle: 'Automated Severe Weather & Heavy Rainfall Push Alerts',
      enableWeatherPush: 'Enable Push Alerts',
      checkAlertsNow: 'Check Now',
      civicLayerLabel: 'Civic Eye Layer',
      civicPending: 'Pending',
      civicInProgress: 'In Progress',
      civicResolved: 'Resolved',
      themeDarkBtn: 'Night Mode',
      themeLightBtn: 'Day Mode',
    },
    or: {
      appTitle: 'ବାଲେଶ୍ୱର ୩୬୦ — ଲାଇଭ୍ ଜିଲ୍ଲା ଡ୍ୟାସବୋର୍ଡ',
      appSubtitle: 'ବାଲେଶ୍ୱର ପାଣିପାଗ, ଚାନ୍ଦିପୁର ଜୁଆର, ଖବର, ସିଭିକ୍ ଆଇ ଏବଂ ପର୍ଯ୍ୟଟନ ମାନଚିତ୍ର',
      refreshBtn: 'ଲାଇଭ୍ ରିଫ୍ରେସ୍ କରନ୍ତୁ',
      navWeather: 'ପାଣିପାଗ ଓ ଜୁଆର',
      navNews: 'ଖବର',
      navMap: 'ପର୍ଯ୍ୟଟନ ମାନଚିତ୍ର',
      navRadar: 'ନିକଟବର୍ତ୍ତୀ ରାଡାର',
      navItinerary: 'ଦିନିକିଆ ଭ୍ରମଣ',
      navCivic: 'ସିଭିକ୍ ଆଇ',
      navTransit: 'ଯାତାୟାତ ଓ ଜରୁରୀ',
      navEvents: 'ପର୍ବ ଓ ହାଟ',
      weatherTitle: 'ବାଲେଶ୍ୱର ଲାଇଭ୍ ପାଣିପାଗ',
      tidesTitle: 'ଚାନ୍ଦିପୁର ବେଳାଭୂମି — ୪୮ ଘଣ୍ଟା ଜୁଆର ସମୟସାରଣୀ',
      walkPlannerTitle: 'ଚାନ୍ଦିପୁର ସମୁଦ୍ର ଶଯ୍ୟା ଭ୍ରମଣ ଯୋଜନା ଓ ୩୦-ମିନିଟ୍ ସତର୍କତା',
      enableTideAlert: '୩୦-ମିନିଟ୍ ଭଟ୍ଟା ସତର୍କତା ଚାଲୁ କରନ୍ତୁ',
      tideAlertEnabled: '୩୦-ମିନିଟ୍ ଭଟ୍ଟା ସତର୍କତା ସକ୍ରିୟ',
      newsTitle: 'ବାଲେଶ୍ୱର ତାଜା ଖବର',
      tourismTitle: 'ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ସ୍ଥଳୀ — ସନ୍ଧାନଯୋଗ୍ୟ ମାନଚିତ୍ର',
      radarTitle: 'ମୋ ଆଖପାଖରେ — ବାଲେଶ୍ୱର ନିକଟବର୍ତ୍ତୀ ରାଡାର',
      useMyGps: 'ମୋ GPS ବ୍ୟବହାର କରନ୍ତୁ',
      itineraryTitle: 'ସ୍ମାର୍ଟ ବାଲେଶ୍ୱର ଦିନିକିଆ ଭ୍ରମଣ ଯୋଜନାକାରୀ',
      civicTitle: 'ସିଭିକ୍ ଆଇ — ନାଗରିକ ଫଟୋ ଅଭିଯୋଗ ଓ ସମାଧାନ ଟ୍ରାକର',
      reportIssueBtn: '+ ଅଭିଯୋଗ ଦାଖଲ',
      transitTitle: 'ବାଲେଶ୍ୱର ଯାତାୟାତ (ରେଳ ଓ ବସ୍) ଏବଂ ଜରୁରୀକାଳୀନ ସହାୟତା',
      offlineReadyBadge: 'ଅଫଲାଇନ୍ ସୁରକ୍ଷିତ',
      eventsTitle: 'ବାଲେଶ୍ୱର ପର୍ବପର୍ବାଣୀ, ମେଳା ଓ ସାପ୍ତାହିକ ହାଟ କ୍ୟାଲେଣ୍ଡର',
      addToCalendar: 'କ୍ୟାଲେଣ୍ଡରରେ ଯୋଡନ୍ତୁ (.ics)',
      focusOnMap: 'ମାନଚିତ୍ରରେ ଦେଖନ୍ତୁ',
      directions: 'ଦିଗନିର୍ଦ୍ଦେଶ ↗',
      callNow: 'କଲ୍ କରନ୍ତୁ',
      statusReported: 'ଅଭିଯୋଗ ଦାଖଲ',
      statusInProgress: 'କାର୍ଯ୍ୟ ଚାଲିଛି',
      statusResolved: 'ସମାଧାନ ହୋଇଛି',
      distanceFilterLabel: 'ବାଲେଶ୍ୱରରୁ ଦୂରତା:',
      distanceAny: 'ସବୁ',
      weatherDetailsTitle: 'ପାଣିପାଗ ବିବରଣୀ',
      humidityLabel: 'ଆର୍ଦ୍ରତା',
      windDirectionLabel: 'ପବନ ଦିଗ ଓ ବେଗ',
      sevenDayForecastTitle: '୭ ଦିନିଆ ପୂର୍ବାନୁମାନ',
      weatherPushTitle: 'ସ୍ୱୟଂଚାଳିତ ପ୍ରବଳ ବର୍ଷା ଓ ବାତ୍ୟା ପୁସ୍ ସତର୍କତା',
      enableWeatherPush: 'ପୁସ୍ ସତର୍କତା ଚାଲୁ କରନ୍ତୁ',
      checkAlertsNow: 'ଏବେ ଯାଞ୍ଚ କରନ୍ତୁ',
      civicLayerLabel: 'ସିଭିକ୍ ଆଇ ସ୍ତର',
      civicPending: 'ବିଚାରାଧୀନ',
      civicInProgress: 'କାର୍ଯ୍ୟ ଚାଲିଛି',
      civicResolved: 'ସମାଧାନ ହୋଇଛି',
      themeDarkBtn: 'ରାତ୍ରି ମୋଡ୍',
      themeLightBtn: 'ଦିବା ମୋଡ୍',
    },
  };

  let currentLang = 'en';
  try {
    const saved = window.localStorage.getItem('baleshwar360_lang');
    if (saved === 'or' || saved === 'en') currentLang = saved;
  } catch (_) {}

  function t(key) {
    return (DICTIONARY[currentLang] && DICTIONARY[currentLang][key]) || DICTIONARY.en[key] || key;
  }

  function applyTranslations() {
    document.documentElement.lang = currentLang === 'or' ? 'or' : 'en';
    document.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (key) {
        el.textContent = t(key);
      }
    });
    document.querySelectorAll('[data-lang-choice]').forEach((btn) => {
      const active = btn.getAttribute('data-lang-choice') === currentLang;
      btn.classList.toggle('active', active);
      btn.setAttribute('aria-pressed', active ? 'true' : 'false');
    });
  }

  function setLang(nextLang) {
    const normalized = nextLang === 'or' ? 'or' : 'en';
    if (normalized === currentLang) return;
    currentLang = normalized;
    try {
      window.localStorage.setItem('baleshwar360_lang', currentLang);
    } catch (_) {}
    applyTranslations();
    window.dispatchEvent(new CustomEvent('baleshwar:langchange', { detail: { lang: currentLang } }));
  }

  window.BaleshwarI18n = {
    getLang: () => currentLang,
    setLang,
    t,
    applyTranslations,
  };

  document.addEventListener('DOMContentLoaded', () => {
    applyTranslations();
    const toggle = document.getElementById('langToggleGroup');
    if (toggle) {
      toggle.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-lang-choice]');
        if (!btn) return;
        setLang(btn.getAttribute('data-lang-choice'));
      });
    }
  });
})();
