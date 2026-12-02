(function initBaleshwarFeatures() {
  'use strict';

  function esc(val) {
    const div = document.createElement('div');
    div.textContent = val == null ? '' : String(val);
    return div.innerHTML;
  }

  function safeUrl(raw) {
    try {
      const parsed = new URL(String(raw || ''), window.location.origin);
      if (parsed.protocol === 'http:' || parsed.protocol === 'https:') return parsed.href;
    } catch (_) {}
    return '#';
  }

  function safePhoneHref(raw) {
    const cleaned = String(raw || '').replace(/[^0-9+]/g, '');
    return cleaned ? `tel:${cleaned}` : '#';
  }

  function tr(key) {
    return window.BaleshwarI18n ? window.BaleshwarI18n.t(key) : key;
  }

  function isOdia() {
    return window.BaleshwarI18n && window.BaleshwarI18n.getLang() === 'or';
  }

  // =========================================================================
  // 1. Chandipur Seabed Walk Countdown & 30-Min High/Low Tide Push Controller
  // =========================================================================
  let latestWalkPlanner = null;
  let latestSolarEvents = [];
  let countdownIntervalId = null;
  let tideAlertArmed = false;
  let tideNotifyHigh = true;
  let tideNotifyLow = true;
  let tideSubscriptionId = null;
  let tideSseSource = null;
  let tideAlertFiredKeys = new Set();

  try {
    tideAlertArmed = window.localStorage.getItem('baleshwar360_tide_alert') === '1';
    tideNotifyHigh = window.localStorage.getItem('baleshwar360_tide_high') !== '0';
    tideNotifyLow = window.localStorage.getItem('baleshwar360_tide_low') !== '0';
    tideSubscriptionId = window.localStorage.getItem('baleshwar360_tide_sub_id') || null;
  } catch (_) {}

  function formatDurationCountdown(msDiff) {
    const clamped = Math.max(0, Math.floor(msDiff / 1000));
    const hrs = Math.floor(clamped / 3600);
    const mins = Math.floor((clamped % 3600) / 60);
    const secs = clamped % 60;
    return `${String(hrs).padStart(2, '0')}h ${String(mins).padStart(2, '0')}m ${String(secs).padStart(2, '0')}s`;
  }

  function showTidePushNotification(title, body) {
    const noteEl = document.getElementById('walkAlertNote');
    if (noteEl) {
      noteEl.textContent = `${title}: ${body}`;
    }
    if (typeof window.Notification === 'function' && window.Notification.permission === 'granted') {
      try {
        new window.Notification(title, { body });
      } catch (_) {}
    }
  }

  function connectTideAlertStream() {
    if (tideSseSource || typeof window.EventSource !== 'function') return;
    try {
      tideSseSource = new window.EventSource('/api/alerts/tides/stream');
      tideSseSource.addEventListener('tide-reminder', (ev) => {
        if (!tideAlertArmed) return;
        try {
          const data = JSON.parse(ev.data || '{}');
          if (data.tideType === 'HIGH_TIDE' && !tideNotifyHigh) return;
          if (data.tideType === 'LOW_TIDE' && !tideNotifyLow) return;
          showTidePushNotification(
            data.title || 'Baleshwar 360 — Chandipur 30-Min Tide Reminder',
            data.message || 'Check Chandipur Beach tide levels before walking.'
          );
        } catch (_) {}
      });
      tideSseSource.onerror = () => {
        if (tideSseSource) {
          try { tideSseSource.close(); } catch (_) {}
          tideSseSource = null;
        }
      };
    } catch (_) {}
  }

  function disconnectTideAlertStream() {
    if (tideSseSource) {
      try { tideSseSource.close(); } catch (_) {}
      tideSseSource = null;
    }
  }

  async function syncTidePushSubscription() {
    if (!tideAlertArmed) {
      disconnectTideAlertStream();
      if (tideSubscriptionId) {
        try {
          await fetch(`/api/alerts/tides/subscriptions/${encodeURIComponent(tideSubscriptionId)}`, { method: 'DELETE' });
        } catch (_) {}
        tideSubscriptionId = null;
        try { window.localStorage.removeItem('baleshwar360_tide_sub_id'); } catch (_) {}
      }
      return;
    }

    if (!tideNotifyHigh && !tideNotifyLow) {
      tideNotifyLow = true;
    }
    connectTideAlertStream();
    try {
      if (tideSubscriptionId) {
        await fetch(`/api/alerts/tides/subscriptions/${encodeURIComponent(tideSubscriptionId)}`, { method: 'DELETE' }).catch(() => {});
      }
      const res = await fetch('/api/alerts/tides/subscriptions', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          subscriberName: 'Balasore Dashboard Visitor',
          channel: 'SSE',
          notifyHighTide: tideNotifyHigh,
          notifyLowTide: tideNotifyLow,
          leadMinutes: 30,
        }),
      });
      if (res.ok) {
        const json = await res.json();
        if (json?.subscription?.id) {
          tideSubscriptionId = json.subscription.id;
          try { window.localStorage.setItem('baleshwar360_tide_sub_id', tideSubscriptionId); } catch (_) {}
        }
      }
    } catch (_) {}
  }

  function updateWalkCountdownClock() {
    const clockEl = document.getElementById('walkCountdownClock');
    if (!clockEl || !latestWalkPlanner) return;

    const targetMs = Number(latestWalkPlanner.countdownTargetMs || Date.parse(latestWalkPlanner.countdownTargetIso));
    const remaining = targetMs - Date.now();
    const prefix = latestWalkPlanner.isWalkSafeNow
      ? (isOdia() ? 'ତଟକୁ ଫେରିବା ସମୟ: ' : 'Exit seabed in ')
      : (isOdia() ? 'ପରବର୍ତ୍ତୀ ସୁରକ୍ଷିତ ଭ୍ରମଣ: ' : 'Safe walk opens in ');
    clockEl.textContent = `${prefix}${formatDurationCountdown(remaining)}`;

    if (tideAlertArmed) {
      const now = Date.now();
      if (tideNotifyLow && latestWalkPlanner.nextLowTideAlertIso) {
        const lowTriggerMs = Date.parse(latestWalkPlanner.nextLowTideAlertIso);
        const lowKey = `LOW_${latestWalkPlanner.nextLowTideAlertIso}`;
        if (now >= lowTriggerMs && !tideAlertFiredKeys.has(lowKey)) {
          tideAlertFiredKeys.add(lowKey);
          showTidePushNotification(
            'Chandipur Low Tide in 30 Min — Safe Walk Window',
            latestWalkPlanner.advisory || 'Chandipur prime low-tide seabed walk window approaching!'
          );
        }
      }
      if (tideNotifyHigh && latestWalkPlanner.nextHighTideAlertIso) {
        const highTriggerMs = Date.parse(latestWalkPlanner.nextHighTideAlertIso);
        const highKey = `HIGH_${latestWalkPlanner.nextHighTideAlertIso}`;
        if (now >= highTriggerMs && !tideAlertFiredKeys.has(highKey)) {
          tideAlertFiredKeys.add(highKey);
          const highClock = latestWalkPlanner.nextHighTide?.time12 || 'soon';
          showTidePushNotification(
            'Chandipur High Tide in 30 Min — Return to Shore',
            `High tide peaks around ${highClock} IST. Begin returning to Chandipur promenade before water surges back.`
          );
        }
      }
    }
  }

  function renderWalkPlannerBanner(tidesPayload) {
    const host = document.getElementById('walkPlannerBanner');
    if (!host || !tidesPayload || !tidesPayload.walkPlanner) return;
    latestWalkPlanner = tidesPayload.walkPlanner;
    latestSolarEvents = Array.isArray(tidesPayload.solarEvents) ? tidesPayload.solarEvents : [];

    const wp = latestWalkPlanner;
    host.className = `walk-planner-banner${wp.isWalkSafeNow ? '' : ' caution'}`;
    const statusText = isOdia() ? (wp.statusBadgeOdia || wp.statusBadge) : wp.statusBadge;
    const solarHtml = latestSolarEvents.slice(0, 4).map((ev) => {
      const icon = ev.type === 'SUNRISE' ? '☀' : '🌇';
      const label = isOdia() ? ev.odiaLabel : ev.label;
      return `<span class="solar-pill">${icon} ${esc(label)} ${esc(ev.time12)} IST</span>`;
    }).join('');

    const lowPushLabel = wp.nextLowTideAlertTime12 && wp.nextLowTide
      ? `Low Tide (-30m): ${wp.nextLowTideAlertTime12} IST (Peak ${wp.nextLowTide.time12})`
      : 'Low Tide (-30m) armed';
    const highPushLabel = wp.nextHighTideAlertTime12 && wp.nextHighTide
      ? `High Tide (-30m): ${wp.nextHighTideAlertTime12} IST (Peak ${wp.nextHighTide.time12})`
      : 'High Tide (-30m) armed';

    const alertBtnLabel = tideAlertArmed ? '30-Min Tide Push ON' : 'Enable 30-Min High/Low Tide Push';
    host.innerHTML = `
      <div>
        <div class="walk-planner-status-row">
          <span class="walk-status-pill">${esc(statusText)}</span>
          <span class="walk-countdown-clock" id="walkCountdownClock">--</span>
        </div>
        <p class="walk-planner-advisory">${esc(wp.advisory)}</p>
        <div class="tide-reminder-pills-row">
          <span class="tide-reminder-pill low">🌊 ${esc(lowPushLabel)}</span>
          <span class="tide-reminder-pill high">⚠️ ${esc(highPushLabel)}</span>
        </div>
        ${solarHtml ? `<div class="solar-pills-row">${solarHtml}</div>` : ''}
      </div>
      <div class="walk-planner-actions">
        <div class="tide-toggle-checks">
          <label><input type="checkbox" id="chkLowTidePush" ${tideNotifyLow ? 'checked' : ''} /> Low Tide (-30m)</label>
          <label><input type="checkbox" id="chkHighTidePush" ${tideNotifyHigh ? 'checked' : ''} /> High Tide (-30m)</label>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;">
          <button type="button" class="${tideAlertArmed ? 'primary-action-btn' : 'secondary-action-btn'}" id="toggleLowTideAlertBtn" aria-pressed="${tideAlertArmed ? 'true' : 'false'}">
            ${esc(alertBtnLabel)}
          </button>
          <button type="button" class="secondary-action-btn" id="testTidePushBtn">Test Push</button>
        </div>
        <span style="font-size:0.74rem;color:#475569;" id="walkAlertNote">
          ${tideAlertArmed ? 'Live SSE + browser push active (30 min before High & Low tide)' : 'Notifies 30 min before next High & Low tide'}
        </span>
      </div>
    `;

    const chkLow = document.getElementById('chkLowTidePush');
    const chkHigh = document.getElementById('chkHighTidePush');
    if (chkLow) {
      chkLow.addEventListener('change', () => {
        tideNotifyLow = chkLow.checked;
        if (!tideNotifyLow && !tideNotifyHigh) {
          tideNotifyHigh = true;
          if (chkHigh) chkHigh.checked = true;
        }
        try { window.localStorage.setItem('baleshwar360_tide_low', tideNotifyLow ? '1' : '0'); } catch (_) {}
        if (tideAlertArmed) syncTidePushSubscription();
      });
    }
    if (chkHigh) {
      chkHigh.addEventListener('change', () => {
        tideNotifyHigh = chkHigh.checked;
        if (!tideNotifyLow && !tideNotifyHigh) {
          tideNotifyLow = true;
          if (chkLow) chkLow.checked = true;
        }
        try { window.localStorage.setItem('baleshwar360_tide_high', tideNotifyHigh ? '1' : '0'); } catch (_) {}
        if (tideAlertArmed) syncTidePushSubscription();
      });
    }

    const alertBtn = document.getElementById('toggleLowTideAlertBtn');
    if (alertBtn) {
      alertBtn.addEventListener('click', async () => {
        tideAlertArmed = !tideAlertArmed;
        try {
          window.localStorage.setItem('baleshwar360_tide_alert', tideAlertArmed ? '1' : '0');
        } catch (_) {}
        if (tideAlertArmed && typeof window.Notification === 'function' && window.Notification.permission === 'default') {
          try {
            await window.Notification.requestPermission();
          } catch (_) {}
        }
        await syncTidePushSubscription();
        renderWalkPlannerBanner(tidesPayload);
      });
    }

    const testBtn = document.getElementById('testTidePushBtn');
    if (testBtn) {
      testBtn.addEventListener('click', async () => {
        testBtn.disabled = true;
        try {
          const desiredType = tideNotifyLow && !tideNotifyHigh ? 'LOW_TIDE' : (tideNotifyHigh && !tideNotifyLow ? 'HIGH_TIDE' : null);
          const res = await fetch('/api/alerts/tides/check', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ forceNotify: true, tideType: desiredType }),
          });
          const data = await res.json();
          const first = Array.isArray(data.reminders) && data.reminders[0];
          if (first) {
            showTidePushNotification(first.title, first.message);
          }
        } catch (_) {
        } finally {
          testBtn.disabled = false;
        }
      });
    }

    if (tideAlertArmed) {
      connectTideAlertStream();
    }

    clearInterval(countdownIntervalId);
    updateWalkCountdownClock();
    countdownIntervalId = setInterval(updateWalkCountdownClock, 1000);
  }

  window.BaleshwarWalkPlanner = {
    updateFromTides: renderWalkPlannerBanner,
  };

  // =========================================================================
  // 2. Nearby Attractions & "What's Around Me" Radar
  // =========================================================================
  let radarCoords = { lat: 21.4934, lon: 86.9135, label: 'Balasore Town' };
  let radarRadiusKm = 35;

  async function loadNearbyRadar() {
    const grid = document.getElementById('nearbyRadarGrid');
    const statusEl = document.getElementById('radarStatusBadge');
    if (!grid) return;

    const params = new URLSearchParams({
      lat: String(radarCoords.lat),
      lon: String(radarCoords.lon),
      radiusKm: String(radarRadiusKm),
    });

    try {
      const res = await fetch(`/api/tourism/locations?${params.toString()}`);
      const data = await res.json();
      const list = Array.isArray(data.locations) ? data.locations : [];
      if (statusEl) {
        statusEl.textContent = `${list.length} within ${radarRadiusKm} km of ${radarCoords.label}`;
      }

      if (!list.length) {
        grid.innerHTML = `<div class="news-empty"><p>No attractions found within ${esc(radarRadiusKm)} km of ${esc(radarCoords.label)}. Try expanding the radius.</p></div>`;
        return;
      }

      grid.innerHTML = list.map((loc) => {
        const navUrl = safeUrl(
          `https://www.openstreetmap.org/directions?from=${encodeURIComponent(radarCoords.lat)},${encodeURIComponent(radarCoords.lon)}&to=${encodeURIComponent(loc.latitude)},${encodeURIComponent(loc.longitude)}`
        );
        const title = isOdia() && loc.odiaName ? `${loc.odiaName} (${loc.name})` : loc.name;
        return `
          <article class="radar-card">
            <div>
              <div class="loc-card-top">
                <span class="badge">${esc(loc.category)}</span>
                <span class="radar-distance-badge">${Number(loc.distanceFromQueryKm || 0).toFixed(1)} km</span>
              </div>
              <h3 style="margin:6px 0 4px;font-size:0.93rem;">${esc(title)}</h3>
              <p style="margin:0;font-size:0.8rem;color:#475569;">${esc(loc.shortDescription)}</p>
            </div>
            <div class="radar-card-actions">
              <button type="button" class="secondary-action-btn" data-jump-loc-id="${esc(loc.id)}">${esc(tr('focusOnMap'))}</button>
              <a class="secondary-action-btn" style="text-decoration:none;" href="${esc(navUrl)}" target="_blank" rel="noopener noreferrer">${esc(tr('directions'))}</a>
            </div>
          </article>
        `;
      }).join('');
    } catch (_) {
      grid.innerHTML = '<div class="news-empty"><p>Unable to scan nearby attractions right now.</p></div>';
    }
  }

  function initNearbyRadar() {
    const gpsBtn = document.getElementById('useGpsRadarBtn');
    const slider = document.getElementById('radarRadiusSlider');
    const radiusLabel = document.getElementById('radarRadiusValue');
    const presetsEl = document.getElementById('radarPresetChips');
    const grid = document.getElementById('nearbyRadarGrid');

    if (slider) {
      slider.addEventListener('input', (e) => {
        radarRadiusKm = Number(e.target.value) || 35;
        if (radiusLabel) radiusLabel.textContent = `${radarRadiusKm} km`;
      });
      slider.addEventListener('change', loadNearbyRadar);
    }

    if (presetsEl) {
      presetsEl.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-radar-lat]');
        if (!btn) return;
        radarCoords = {
          lat: Number(btn.dataset.radarLat),
          lon: Number(btn.dataset.radarLon),
          label: btn.dataset.radarLabel || 'Balasore',
        };
        presetsEl.querySelectorAll('.chip').forEach((c) => c.classList.toggle('active', c === btn));
        loadNearbyRadar();
      });
    }

    if (gpsBtn) {
      gpsBtn.addEventListener('click', () => {
        if (!navigator.geolocation) {
          radarCoords = { lat: 21.4934, lon: 86.9135, label: 'Balasore Town (Default)' };
          loadNearbyRadar();
          return;
        }
        gpsBtn.disabled = true;
        navigator.geolocation.getCurrentPosition(
          (pos) => {
            gpsBtn.disabled = false;
            radarCoords = {
              lat: Number(pos.coords.latitude.toFixed(5)),
              lon: Number(pos.coords.longitude.toFixed(5)),
              label: 'Your GPS Location',
            };
            loadNearbyRadar();
          },
          () => {
            gpsBtn.disabled = false;
            radarCoords = { lat: 21.4934, lon: 86.9135, label: 'Balasore Town (GPS Fallback)' };
            loadNearbyRadar();
          },
          { timeout: 6000 }
        );
      });
    }

    if (grid) {
      grid.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-jump-loc-id]');
        if (!btn) return;
        const locId = btn.dataset.jumpLocId;
        if (typeof window.focusLocationOnMap === 'function') {
          document.getElementById('tourismExplorerSection')?.scrollIntoView({ behavior: 'smooth' });
          window.focusLocationOnMap(locId, true);
        }
      });
    }

    loadNearbyRadar();
  }

  // =========================================================================
  // 3. Smart Balasore Day-Trip Itinerary Builder
  // =========================================================================
  let activeItineraryPreset = 'coastal_heritage';

  async function loadItinerary(preset = activeItineraryPreset) {
    activeItineraryPreset = preset;
    const summaryEl = document.getElementById('itinerarySummaryBar');
    const stopsEl = document.getElementById('itineraryStopsList');
    if (!stopsEl) return;

    try {
      const res = await fetch(`/api/itinerary/balasore?preset=${encodeURIComponent(preset)}`);
      const data = await res.json();
      const title = isOdia() && data.odiaTitle ? data.odiaTitle : data.title;
      if (summaryEl) {
        summaryEl.innerHTML = `
          <div>
            <strong>${esc(title)}</strong>
            <div style="font-size:0.8rem;color:#475569;margin-top:2px;">${esc(data.summary || '')}</div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <span class="badge">${esc(data.durationLabel || '')}</span>
            <span class="badge">${esc(data.totalDistanceKm)} km • ~${esc(data.estimatedDriveMinutes)} min drive</span>
            ${data.tideSynced ? '<span class="badge" style="background:#ccfbf1;color:#0f766e;">Tide-Synced</span>' : ''}
          </div>
        `;
      }

      stopsEl.innerHTML = (data.stops || []).map((stop) => {
        const name = isOdia() && stop.odiaName ? `${stop.odiaName} — ${stop.name}` : stop.name;
        return `
          <article class="itinerary-stop-card${stop.tideSynced ? ' tide-synced' : ''}">
            <div class="stop-number">${esc(stop.order)}</div>
            <div>
              <div class="stop-head">
                <strong>${esc(name)}</strong>
                <span class="stop-time-pill">${esc(stop.scheduledTime)}</span>
              </div>
              <div style="font-size:0.8rem;color:#475569;margin-top:3px;">${esc(stop.shortDescription)}</div>
              <div class="stop-tip">${esc(stop.tip)}</div>
              <div style="margin-top:6px;display:flex;gap:10px;align-items:center;flex-wrap:wrap;font-size:0.75rem;color:#64748b;">
                <span>Leg: ${esc(stop.legDistanceKm)} km (~${esc(stop.estDriveMinutes)} min)</span>
                <button type="button" class="news-reset-btn" data-itinerary-focus="${esc(stop.locationId)}">${esc(tr('focusOnMap'))}</button>
              </div>
            </div>
          </article>
        `;
      }).join('');
    } catch (_) {
      stopsEl.innerHTML = '<div class="news-empty"><p>Unable to generate itinerary right now.</p></div>';
    }
  }

  function initItineraryBuilder() {
    const chips = document.getElementById('itineraryPresetChips');
    const stopsEl = document.getElementById('itineraryStopsList');
    if (chips) {
      chips.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-preset]');
        if (!btn) return;
        chips.querySelectorAll('.chip').forEach((c) => {
          const active = c === btn;
          c.classList.toggle('active', active);
          c.setAttribute('aria-selected', active ? 'true' : 'false');
        });
        loadItinerary(btn.dataset.preset);
      });
    }
    if (stopsEl) {
      stopsEl.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-itinerary-focus]');
        if (!btn) return;
        if (typeof window.focusLocationOnMap === 'function') {
          document.getElementById('tourismExplorerSection')?.scrollIntoView({ behavior: 'smooth' });
          window.focusLocationOnMap(btn.dataset.itineraryFocus, true);
        }
      });
    }
    loadItinerary(activeItineraryPreset);
  }

  // =========================================================================
  // 4. Civic Eye Community Photo Reports & Resolution Tracker
  // =========================================================================
  const MAX_CIVIC_PHOTOS = 4;
  let civicCategory = 'ALL';
  let civicStatus = 'ALL';
  let civicPendingPhotoDataUrls = [];
  let civicReportsById = new Map();
  let civicLightboxState = { title: '', photos: [], index: 0 };

  function isSafeCivicPhotoSrc(src) {
    if (!src || typeof src !== 'string') return false;
    const trimmed = src.trim();
    if (/^data:image\/(png|jpeg|jpg|webp|svg\+xml);base64,[A-Za-z0-9+/=]+$/i.test(trimmed)) {
      return true;
    }
    return safeUrl(trimmed) !== '#';
  }

  function extractReportPhotos(rep) {
    const rawList = Array.isArray(rep && rep.photoUrls) && rep.photoUrls.length
      ? rep.photoUrls
      : (rep && rep.photoUrl ? [rep.photoUrl] : []);
    return rawList.filter(isSafeCivicPhotoSrc).slice(0, MAX_CIVIC_PHOTOS);
  }

  function compressImageFileToDataUrl(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        const img = new Image();
        img.onload = () => {
          const maxDim = 640;
          const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
          const canvas = document.createElement('canvas');
          canvas.width = Math.max(1, Math.round(img.width * scale));
          canvas.height = Math.max(1, Math.round(img.height * scale));
          const ctx = canvas.getContext('2d');
          ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
          resolve(canvas.toDataURL('image/jpeg', 0.72));
        };
        img.onerror = () => reject(new Error('Invalid image file'));
        img.src = String(reader.result || '');
      };
      reader.onerror = () => reject(new Error('Could not read file'));
      reader.readAsDataURL(file);
    });
  }

  function civicStatusLabel(status) {
    if (status === 'IN_PROGRESS') return tr('statusInProgress');
    if (status === 'RESOLVED') return tr('statusResolved');
    return tr('statusReported');
  }

  function renderCivicPhotoGalleryHtml(rep) {
    const photos = extractReportPhotos(rep);
    if (!photos.length) return '';

    if (photos.length === 1) {
      return `
        <div class="civic-single-photo-wrap">
          <img
            class="civic-photo-thumb civic-gallery-open-trigger"
            src="${esc(photos[0])}"
            alt="${esc(rep.title)}"
            loading="lazy"
            data-lightbox-report="${esc(rep.id)}"
            data-lightbox-index="0"
          />
        </div>
      `;
    }

    const slidesHtml = photos.map((url, idx) => `
      <div class="civic-gallery-slide" data-slide-index="${idx}">
        <img
          src="${esc(url)}"
          alt="${esc(rep.title)} — photo ${idx + 1} of ${photos.length}"
          loading="lazy"
          class="civic-gallery-open-trigger"
          data-lightbox-report="${esc(rep.id)}"
          data-lightbox-index="${idx}"
        />
      </div>
    `).join('');

    const dotsHtml = photos.map((_, idx) => `
      <button
        type="button"
        class="civic-gallery-dot${idx === 0 ? ' active' : ''}"
        data-gallery-dot="${idx}"
        aria-label="View photo ${idx + 1} of ${photos.length}"
        aria-pressed="${idx === 0 ? 'true' : 'false'}"
      ></button>
    `).join('');

    return `
      <div class="civic-gallery" data-civic-gallery="${esc(rep.id)}" data-photo-count="${photos.length}">
        <div class="civic-gallery-track" tabindex="0" aria-label="Swipeable photos for ${esc(rep.title)}">
          ${slidesHtml}
        </div>
        <span class="civic-gallery-counter" aria-live="polite">1 / ${photos.length}</span>
        <span class="civic-gallery-swipe-hint">Swipe ↔</span>
        <button type="button" class="civic-gallery-nav prev" data-gallery-dir="-1" aria-label="Previous photo" hidden>‹</button>
        <button type="button" class="civic-gallery-nav next" data-gallery-dir="1" aria-label="Next photo">›</button>
        <div class="civic-gallery-dots" role="tablist" aria-label="Photo indicators">
          ${dotsHtml}
        </div>
      </div>
    `;
  }

  function syncCivicGalleryUi(galleryEl, forcedIndex) {
    if (!galleryEl) return;
    const track = galleryEl.querySelector('.civic-gallery-track');
    const count = Number(galleryEl.dataset.photoCount || 0);
    if (!track || count <= 1) return;
    const slideWidth = track.clientWidth || 1;
    const activeIdx = Number.isInteger(forcedIndex)
      ? Math.max(0, Math.min(count - 1, forcedIndex))
      : Math.max(0, Math.min(count - 1, Math.round(track.scrollLeft / slideWidth)));

    const counter = galleryEl.querySelector('.civic-gallery-counter');
    if (counter) counter.textContent = `${activeIdx + 1} / ${count}`;

    const prevBtn = galleryEl.querySelector('.civic-gallery-nav.prev');
    const nextBtn = galleryEl.querySelector('.civic-gallery-nav.next');
    if (prevBtn) prevBtn.hidden = activeIdx <= 0;
    if (nextBtn) nextBtn.hidden = activeIdx >= count - 1;

    galleryEl.querySelectorAll('.civic-gallery-dot').forEach((dot, idx) => {
      const isActive = idx === activeIdx;
      dot.classList.toggle('active', isActive);
      dot.setAttribute('aria-pressed', isActive ? 'true' : 'false');
    });
  }

  function scrollCivicGalleryTo(galleryEl, targetIdx) {
    if (!galleryEl) return;
    const track = galleryEl.querySelector('.civic-gallery-track');
    const count = Number(galleryEl.dataset.photoCount || 0);
    if (!track || count <= 1) return;
    const clamped = Math.max(0, Math.min(count - 1, targetIdx));
    track.scrollTo({ left: clamped * track.clientWidth, behavior: 'smooth' });
    syncCivicGalleryUi(galleryEl, clamped);
  }

  function ensureCivicLightboxModal() {
    let overlay = document.getElementById('civicPhotoLightbox');
    if (overlay) return overlay;
    overlay = document.createElement('div');
    overlay.id = 'civicPhotoLightbox';
    overlay.className = 'civic-lightbox-overlay';
    overlay.hidden = true;
    overlay.setAttribute('role', 'dialog');
    overlay.setAttribute('aria-modal', 'true');
    overlay.setAttribute('aria-label', 'Civic Eye Photo Viewer');
    overlay.innerHTML = `
      <div class="civic-lightbox-dialog">
        <div class="civic-lightbox-head">
          <div>
            <strong id="civicLightboxTitle"></strong>
            <span id="civicLightboxCounter" class="civic-lightbox-counter"></span>
          </div>
          <button type="button" id="civicLightboxCloseBtn" class="civic-lightbox-close" aria-label="Close photo viewer">✕</button>
        </div>
        <div class="civic-lightbox-stage">
          <button type="button" id="civicLightboxPrevBtn" class="civic-lightbox-arrow prev" aria-label="Previous photo">‹</button>
          <img id="civicLightboxImg" class="civic-lightbox-img" src="" alt="" />
          <button type="button" id="civicLightboxNextBtn" class="civic-lightbox-arrow next" aria-label="Next photo">›</button>
        </div>
        <div id="civicLightboxDots" class="civic-lightbox-dots"></div>
      </div>
    `;
    document.body.appendChild(overlay);

    const closeLightbox = () => {
      overlay.hidden = true;
    };

    overlay.addEventListener('click', (e) => {
      if (e.target === overlay) closeLightbox();
    });
    overlay.querySelector('#civicLightboxCloseBtn')?.addEventListener('click', closeLightbox);
    overlay.querySelector('#civicLightboxPrevBtn')?.addEventListener('click', () => {
      if (civicLightboxState.index > 0) {
        civicLightboxState.index -= 1;
        renderCivicLightboxFrame();
      }
    });
    overlay.querySelector('#civicLightboxNextBtn')?.addEventListener('click', () => {
      if (civicLightboxState.index < civicLightboxState.photos.length - 1) {
        civicLightboxState.index += 1;
        renderCivicLightboxFrame();
      }
    });
    overlay.querySelector('#civicLightboxDots')?.addEventListener('click', (e) => {
      const dot = e.target.closest('button[data-lb-idx]');
      if (!dot) return;
      civicLightboxState.index = Number(dot.dataset.lbIdx) || 0;
      renderCivicLightboxFrame();
    });
    document.addEventListener('keydown', (e) => {
      if (overlay.hidden) return;
      if (e.key === 'Escape') closeLightbox();
      if (e.key === 'ArrowLeft' && civicLightboxState.index > 0) {
        civicLightboxState.index -= 1;
        renderCivicLightboxFrame();
      }
      if (e.key === 'ArrowRight' && civicLightboxState.index < civicLightboxState.photos.length - 1) {
        civicLightboxState.index += 1;
        renderCivicLightboxFrame();
      }
    });

    return overlay;
  }

  function renderCivicLightboxFrame() {
    const overlay = ensureCivicLightboxModal();
    const { title, photos, index } = civicLightboxState;
    if (!photos.length) return;
    const imgEl = overlay.querySelector('#civicLightboxImg');
    const titleEl = overlay.querySelector('#civicLightboxTitle');
    const counterEl = overlay.querySelector('#civicLightboxCounter');
    const prevBtn = overlay.querySelector('#civicLightboxPrevBtn');
    const nextBtn = overlay.querySelector('#civicLightboxNextBtn');
    const dotsEl = overlay.querySelector('#civicLightboxDots');

    if (imgEl) {
      imgEl.src = photos[index];
      imgEl.alt = `${title} — photo ${index + 1} of ${photos.length}`;
    }
    if (titleEl) titleEl.textContent = title;
    if (counterEl) counterEl.textContent = `${index + 1} / ${photos.length}`;
    if (prevBtn) prevBtn.hidden = photos.length <= 1 || index <= 0;
    if (nextBtn) nextBtn.hidden = photos.length <= 1 || index >= photos.length - 1;
    if (dotsEl) {
      dotsEl.innerHTML = photos.length > 1
        ? photos.map((_, i) => `<button type="button" class="civic-gallery-dot${i === index ? ' active' : ''}" data-lb-idx="${i}" aria-label="View photo ${i + 1}"></button>`).join('')
        : '';
    }
  }

  function openCivicLightbox(reportId, startIndex = 0) {
    const rep = civicReportsById.get(reportId);
    if (!rep) return;
    const photos = extractReportPhotos(rep);
    if (!photos.length) return;
    civicLightboxState = {
      title: rep.title || 'Civic Eye Report',
      photos,
      index: Math.max(0, Math.min(photos.length - 1, Number(startIndex) || 0)),
    };
    const overlay = ensureCivicLightboxModal();
    renderCivicLightboxFrame();
    overlay.hidden = false;
  }

  function renderPendingCivicPhotoPreviewStrip() {
    const strip = document.getElementById('civicPhotoPreviewStrip');
    const legacyPreview = document.getElementById('civicPhotoPreview');
    if (legacyPreview) legacyPreview.hidden = true;
    if (!strip) return;
    if (!civicPendingPhotoDataUrls.length) {
      strip.hidden = true;
      strip.innerHTML = '';
      return;
    }
    strip.hidden = false;
    strip.innerHTML = civicPendingPhotoDataUrls.map((url, idx) => `
      <div class="civic-preview-thumb-wrap">
        <img src="${esc(url)}" alt="Attached civic photo ${idx + 1}" />
        <span class="civic-preview-badge">#${idx + 1}</span>
        <button type="button" class="civic-preview-remove" data-remove-pending-photo="${idx}" aria-label="Remove photo ${idx + 1}">✕</button>
      </div>
    `).join('');
  }

  function waitForAnimationMs(ms) {
    if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      return Promise.resolve();
    }
    return new Promise((resolve) => window.setTimeout(resolve, ms));
  }

  async function loadCivicReports(options = {}) {
    const { animateOut = false, highlightId = null } = options;
    const grid = document.getElementById('civicReportsGrid');
    const countBadge = document.getElementById('civicCountBadge');
    if (!grid) return;

    if (animateOut && grid.querySelector('.civic-card')) {
      grid.classList.add('is-filtering-out');
      await waitForAnimationMs(150);
    }

    const params = new URLSearchParams({ category: civicCategory, status: civicStatus });
    try {
      const res = await fetch(`/api/civic/reports?${params.toString()}`);
      const data = await res.json();
      const reports = Array.isArray(data.reports) ? data.reports : [];
      civicReportsById = new Map(reports.map((r) => [r.id, r]));
      if (countBadge) {
        countBadge.textContent = `${data.count || 0} / ${data.totalCount || 0} Reports`;
      }

      grid.classList.remove('is-filtering-out');

      if (!reports.length) {
        grid.innerHTML = '<div class="news-empty civic-card is-entering"><p>No civic reports match this filter.</p></div>';
        return;
      }

      grid.innerHTML = reports.map((rep, idx) => {
        const galleryHtml = renderCivicPhotoGalleryHtml(rep);
        const isHighlighted = highlightId && rep.id === highlightId;
        const cardClasses = isHighlighted
          ? 'civic-card is-status-updated'
          : 'civic-card is-entering';
        const pillClasses = `civic-status-pill ${esc(rep.status)}${isHighlighted ? ' is-pulsing' : ''}`;
        return `
          <article class="${cardClasses}" data-civic-id="${esc(rep.id)}" data-civic-status="${esc(rep.status)}" style="--civic-index: ${Math.min(idx, 10)};">
            <div class="loc-card-top">
              <span class="badge">${esc(rep.category)}</span>
              <span class="${pillClasses}">${esc(civicStatusLabel(rep.status))}</span>
            </div>
            ${galleryHtml}
            <h3 style="margin:2px 0;font-size:0.95rem;">${esc(rep.title)}</h3>
            <p style="margin:0;font-size:0.82rem;color:#475569;">${esc(rep.description)}</p>
            <div style="font-size:0.75rem;color:#64748b;">
              <strong>${esc(rep.ward)}</strong> • ${esc(rep.address)} • by ${esc(rep.reporterName)}
            </div>
            <div class="civic-card-footer">
              <button type="button" class="upvote-btn" data-upvote-id="${esc(rep.id)}">▲ Upvote (${esc(rep.upvotes)})</button>
              <button type="button" class="secondary-action-btn" style="padding:5px 10px;font-size:0.75rem;" data-focus-civic-map="${esc(rep.id)}">${esc(tr('focusOnMap'))}</button>
              <select class="status-select" data-status-id="${esc(rep.id)}" aria-label="Update civic report status">
                <option value="REPORTED"${rep.status === 'REPORTED' ? ' selected' : ''}>${esc(tr('statusReported'))}</option>
                <option value="IN_PROGRESS"${rep.status === 'IN_PROGRESS' ? ' selected' : ''}>${esc(tr('statusInProgress'))}</option>
                <option value="RESOLVED"${rep.status === 'RESOLVED' ? ' selected' : ''}>${esc(tr('statusResolved'))}</option>
              </select>
            </div>
          </article>
        `;
      }).join('');

      grid.querySelectorAll('.civic-gallery').forEach((galleryEl) => {
        const track = galleryEl.querySelector('.civic-gallery-track');
        if (!track) return;
        let scrollRaf = 0;
        track.addEventListener('scroll', () => {
          if (scrollRaf) return;
          scrollRaf = window.requestAnimationFrame(() => {
            scrollRaf = 0;
            syncCivicGalleryUi(galleryEl);
          });
        }, { passive: true });
      });

      if (civicCategory === 'ALL' && civicStatus === 'ALL') {
        window.dispatchEvent(new CustomEvent('baleshwar:civicchange', { detail: { reports } }));
      }
    } catch (_) {
      grid.classList.remove('is-filtering-out');
      grid.innerHTML = '<div class="news-empty"><p>Unable to load Civic Eye reports right now.</p></div>';
    }
  }

  function initCivicEye() {
    const catChips = document.getElementById('civicCategoryChips');
    const statusFilter = document.getElementById('civicStatusFilter');
    const toggleBtn = document.getElementById('toggleAddCivicBtn');
    const panel = document.getElementById('addCivicPanel');
    const form = document.getElementById('addCivicForm');
    const photoInput = document.getElementById('civicPhotoInput');
    const previewStrip = document.getElementById('civicPhotoPreviewStrip');
    const grid = document.getElementById('civicReportsGrid');

    if (catChips) {
      catChips.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-civic-cat]');
        if (!btn) return;
        const nextCat = btn.dataset.civicCat || 'ALL';
        if (nextCat === civicCategory) return;
        civicCategory = nextCat;
        catChips.querySelectorAll('.chip').forEach((c) => c.classList.toggle('active', c === btn));
        loadCivicReports({ animateOut: true });
      });
    }

    if (statusFilter) {
      statusFilter.addEventListener('change', (e) => {
        civicStatus = e.target.value || 'ALL';
        loadCivicReports({ animateOut: true });
      });
    }

    if (toggleBtn && panel) {
      toggleBtn.addEventListener('click', () => {
        panel.hidden = !panel.hidden;
        toggleBtn.setAttribute('aria-expanded', panel.hidden ? 'false' : 'true');
      });
    }

    if (photoInput) {
      photoInput.addEventListener('change', async (e) => {
        const files = Array.from(e.target.files || []).slice(0, MAX_CIVIC_PHOTOS);
        if (!files.length) {
          civicPendingPhotoDataUrls = [];
          renderPendingCivicPhotoPreviewStrip();
          return;
        }
        const compressed = [];
        for (const file of files) {
          try {
            const dataUrl = await compressImageFileToDataUrl(file);
            if (dataUrl) compressed.push(dataUrl);
          } catch (_) {}
        }
        civicPendingPhotoDataUrls = compressed.slice(0, MAX_CIVIC_PHOTOS);
        renderPendingCivicPhotoPreviewStrip();
      });
    }

    if (previewStrip) {
      previewStrip.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-remove-pending-photo]');
        if (!btn) return;
        const idx = Number(btn.dataset.removePendingPhoto);
        if (Number.isInteger(idx) && idx >= 0 && idx < civicPendingPhotoDataUrls.length) {
          civicPendingPhotoDataUrls.splice(idx, 1);
          renderPendingCivicPhotoPreviewStrip();
        }
      });
    }

    if (form) {
      form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const statusEl = document.getElementById('addCivicStatus');
        const payload = {
          title: form.title.value.trim(),
          category: form.category.value,
          ward: form.ward.value.trim(),
          address: form.address.value.trim(),
          reporterName: form.reporterName.value.trim(),
          description: form.description.value.trim(),
          photoUrl: civicPendingPhotoDataUrls[0] || '',
          photoUrls: [...civicPendingPhotoDataUrls],
        };
        if (statusEl) {
          statusEl.className = 'form-status';
          statusEl.textContent = 'Submitting report…';
        }
        try {
          const res = await fetch('/api/civic/reports', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload),
          });
          const json = await res.json();
          if (!res.ok) {
            if (statusEl) {
              statusEl.className = 'form-status error';
              statusEl.textContent = Array.isArray(json.details) ? json.details.join(' • ') : (json.error || 'Failed');
            }
            return;
          }
          form.reset();
          civicPendingPhotoDataUrls = [];
          renderPendingCivicPhotoPreviewStrip();
          if (statusEl) {
            statusEl.className = 'form-status success';
            statusEl.textContent = 'Civic Eye report published!';
          }
          loadCivicReports({ highlightId: json?.report?.id || null });
          window.dispatchEvent(new CustomEvent('baleshwar:civicchange'));
        } catch (err) {
          if (statusEl) {
            statusEl.className = 'form-status error';
            statusEl.textContent = `Network error: ${err.message}`;
          }
        }
      });
    }

    if (grid) {
      grid.addEventListener('click', async (e) => {
        const navBtn = e.target.closest('button[data-gallery-dir]');
        if (navBtn) {
          const galleryEl = navBtn.closest('.civic-gallery');
          const track = galleryEl && galleryEl.querySelector('.civic-gallery-track');
          if (galleryEl && track) {
            const currentIdx = Math.round(track.scrollLeft / (track.clientWidth || 1));
            scrollCivicGalleryTo(galleryEl, currentIdx + Number(navBtn.dataset.galleryDir || 0));
          }
          return;
        }
        const dotBtn = e.target.closest('button[data-gallery-dot]');
        if (dotBtn) {
          const galleryEl = dotBtn.closest('.civic-gallery');
          scrollCivicGalleryTo(galleryEl, Number(dotBtn.dataset.galleryDot || 0));
          return;
        }
        const imgTrigger = e.target.closest('.civic-gallery-open-trigger');
        if (imgTrigger) {
          openCivicLightbox(imgTrigger.dataset.lightboxReport, Number(imgTrigger.dataset.lightboxIndex || 0));
          return;
        }
        const mapBtn = e.target.closest('button[data-focus-civic-map]');
        if (mapBtn && typeof window.focusCivicReportOnMap === 'function') {
          window.focusCivicReportOnMap(mapBtn.dataset.focusCivicMap);
          return;
        }
        const upBtn = e.target.closest('button[data-upvote-id]');
        if (!upBtn) return;
        const id = upBtn.dataset.upvoteId;
        upBtn.disabled = true;
        try {
          const res = await fetch(`/api/civic/reports/${encodeURIComponent(id)}/upvote`, { method: 'POST' });
          if (res.ok) {
            await loadCivicReports({ highlightId: id });
            window.dispatchEvent(new CustomEvent('baleshwar:civicchange'));
          }
        } finally {
          upBtn.disabled = false;
        }
      });

      grid.addEventListener('change', async (e) => {
        const sel = e.target.closest('select[data-status-id]');
        if (!sel) return;
        const id = sel.dataset.statusId;
        const newStatus = sel.value;
        const cardEl = sel.closest('.civic-card');
        const pillEl = cardEl ? cardEl.querySelector('.civic-status-pill') : null;

        if (cardEl) {
          cardEl.classList.remove('is-entering', 'is-status-updated');
          cardEl.classList.add('is-status-updating');
          cardEl.setAttribute('data-civic-status', newStatus);
        }
        if (pillEl) {
          pillEl.className = `civic-status-pill ${newStatus} is-pulsing`;
          pillEl.textContent = civicStatusLabel(newStatus);
        }

        await fetch(`/api/civic/reports/${encodeURIComponent(id)}/status`, {
          method: 'PATCH',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ status: newStatus }),
        });

        // If an active status filter is selected and the updated report no longer matches, play exit animation first
        if (cardEl && civicStatus !== 'ALL' && newStatus !== civicStatus) {
          cardEl.classList.remove('is-status-updating');
          cardEl.classList.add('is-exiting');
          await waitForAnimationMs(165);
          await loadCivicReports({ animateOut: false });
        } else {
          await loadCivicReports({ animateOut: false, highlightId: id });
        }
        window.dispatchEvent(new CustomEvent('baleshwar:civicchange'));
      });
    }

    loadCivicReports();
  }

  // =========================================================================
  // 5. Balasore Transit & Offline-Ready Emergency Directory
  // =========================================================================
  const EMERGENCY_CACHE_KEY = 'baleshwar360_emergency_offline_v1';

  function renderEmergencyData(data) {
    const helpEl = document.getElementById('emergencyHelplinesList');
    const shelterEl = document.getElementById('cycloneSheltersList');
    if (helpEl) {
      helpEl.innerHTML = (data.helplines || []).map((item) => {
        const label = isOdia() && item.odiaLabel ? item.odiaLabel : item.label;
        return `
          <div class="emergency-row">
            <div>
              <div style="font-weight:700;font-size:0.84rem;">${esc(label)}</div>
              <div style="font-size:0.74rem;color:#64748b;">${esc(item.category)} • ${esc(item.phone)}</div>
            </div>
            <a class="call-pill-btn" href="${esc(safePhoneHref(item.phone))}">${esc(tr('callNow'))} ${esc(item.phone)}</a>
          </div>
        `;
      }).join('');
    }
    if (shelterEl) {
      shelterEl.innerHTML = (data.cycloneShelters || []).map((sh) => {
        const name = isOdia() && sh.odiaName ? sh.odiaName : sh.name;
        const mapsUrl = safeUrl(`https://www.openstreetmap.org/?mlat=${encodeURIComponent(sh.latitude)}&mlon=${encodeURIComponent(sh.longitude)}#map=14/${encodeURIComponent(sh.latitude)}/${encodeURIComponent(sh.longitude)}`);
        return `
          <div class="shelter-card">
            <div style="display:flex;justify-content:space-between;gap:8px;">
              <strong>${esc(name)}</strong>
              <span class="badge">Cap: ${esc(sh.capacity)}</span>
            </div>
            <div style="color:#475569;margin-top:3px;">${esc(sh.block)} • ${esc(sh.elevationNote)}</div>
            <div style="margin-top:5px;">
              <a style="color:#0284c7;font-weight:700;text-decoration:none;" href="${esc(mapsUrl)}" target="_blank" rel="noopener noreferrer">${esc(tr('directions'))}</a>
            </div>
          </div>
        `;
      }).join('');
    }
  }

  const busScheduleState = {
    from: 'sahadevkhunta',
    to: 'chandipur',
    q: '',
    timeWindow: 'ALL',
    busType: 'ALL',
    hubsLoaded: false,
    popularCorridors: [],
  };
  let busSearchDebounce = null;

  function renderBusPopularCorridors() {
    const host = document.getElementById('busPopularCorridors');
    if (!host || !busScheduleState.popularCorridors.length) return;
    host.innerHTML = busScheduleState.popularCorridors.map((c) => {
      const active = busScheduleState.from === c.from && busScheduleState.to === c.to;
      const label = isOdia() && c.odiaLabel ? c.odiaLabel : c.label;
      return `<button type="button" class="bus-pop-pill${active ? ' active' : ''}" data-bus-pop-from="${esc(c.from)}" data-bus-pop-to="${esc(c.to)}">${esc(label)}</button>`;
    }).join('');
  }

  function populateBusHubSelectors(hubs, popularCorridors) {
    const originSel = document.getElementById('busOriginSelect');
    const destSel = document.getElementById('busDestSelect');
    if (Array.isArray(popularCorridors) && popularCorridors.length) {
      busScheduleState.popularCorridors = popularCorridors;
    }
    if (!originSel || !destSel || !Array.isArray(hubs) || !hubs.length) return;

    const optionsHtml = [
      `<option value="">${esc(isOdia() ? 'ଯେକୌଣସି ହବ୍' : 'Any Balasore Hub')}</option>`,
      ...hubs.map((h) => {
        const label = isOdia() && h.odiaName ? `${h.odiaName} (${h.shortName})` : `${h.name} — ${h.zone}`;
        return `<option value="${esc(h.id)}">${esc(label)}</option>`;
      }),
    ].join('');

    originSel.innerHTML = optionsHtml;
    destSel.innerHTML = optionsHtml;
    originSel.value = busScheduleState.from || '';
    destSel.value = busScheduleState.to || '';
    busScheduleState.hubsLoaded = true;
    renderBusPopularCorridors();
  }

  async function searchBusSchedules() {
    const busesEl = document.getElementById('blsBusesList');
    const countBadge = document.getElementById('busScheduleCountBadge');
    if (!busesEl) return;

    const params = new URLSearchParams({
      from: busScheduleState.from || '',
      to: busScheduleState.to || '',
      q: busScheduleState.q || '',
      timeWindow: busScheduleState.timeWindow || 'ALL',
      busType: busScheduleState.busType || 'ALL',
      limit: '12',
    });

    try {
      const res = await fetch(`/api/transit/buses/search?${params.toString()}`);
      const data = await res.json();
      if (!busScheduleState.hubsLoaded && Array.isArray(data.hubs)) {
        populateBusHubSelectors(data.hubs, data.popularCorridors);
      } else {
        renderBusPopularCorridors();
      }
      if (countBadge) {
        countBadge.textContent = `${data.totalMatched || 0} Departures`;
      }

      const list = Array.isArray(data.schedules) ? data.schedules : [];
      if (!list.length) {
        busesEl.innerHTML = `
          <div class="bus-empty-box">
            <strong>No direct scheduled buses match this query.</strong>
            <div style="font-size:0.76rem;color:#64748b;margin-top:3px;">Try switching to All Day, swapping direction, or choosing Sahadevkhunta Bus Stand.</div>
          </div>
        `;
        return;
      }

      busesEl.innerHTML = list.map((trip) => {
        const originLabel = isOdia() && trip.originOdiaName ? trip.originOdiaName : trip.originShortName;
        const destLabel = isOdia() && trip.destinationOdiaName ? trip.destinationOdiaName : trip.destinationShortName;
        const serviceLabel = isOdia() && trip.odiaServiceName ? trip.odiaServiceName : trip.serviceName;
        const stopsLabel = trip.intermediateStopsCount === 0
          ? 'Non-stop'
          : `${trip.intermediateStopsCount} hub ${trip.intermediateStopsCount === 1 ? 'stop' : 'stops'}`;
        const stopsHtml = (trip.stopTimings || []).map((st) => `
          <div class="bus-stop-row${st.isOrigin || st.isDestination ? ' endpoint' : ''}">
            <span>${esc(isOdia() && st.odiaHubName ? st.odiaHubName : st.hubName)}</span>
            <strong>${esc(st.timeFormatted)}</strong>
          </div>
        `).join('');

        return `
          <article class="bus-trip-card" data-trip-id="${esc(trip.tripId)}">
            <div class="bus-trip-top">
              <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                <span class="bus-route-pill ${esc(trip.busType)}">${esc(trip.routeNumber)}</span>
                <span style="font-size:0.74rem;color:#475569;font-weight:600;">${esc(trip.busTypeLabel)} • ${esc(trip.bayPlatform)}</span>
              </div>
              <span class="bus-fare-pill">₹${esc(trip.fareInr)}</span>
            </div>
            <div class="bus-trip-times">
              <div>
                <div class="bus-time-main">${esc(trip.departureTime)}</div>
                <div class="bus-hub-sub">${esc(originLabel)}</div>
              </div>
              <div class="bus-trip-mid">
                <div class="bus-duration-label">${esc(trip.durationLabel)}</div>
                <div class="bus-timeline-bar"></div>
                <div class="bus-stops-sub">${esc(stopsLabel)}</div>
              </div>
              <div style="text-align:right;">
                <div class="bus-time-main">${esc(trip.arrivalTime)}</div>
                <div class="bus-hub-sub">${esc(destLabel)}</div>
              </div>
            </div>
            <div class="bus-trip-foot">
              <span style="font-size:0.74rem;color:#64748b;">${esc(serviceLabel)} • ${esc(trip.frequency)}</span>
              <button type="button" class="news-reset-btn" data-toggle-bus-stops="${esc(trip.tripId)}" aria-expanded="false">Stop timings ▾</button>
            </div>
            <div class="bus-stops-timeline" data-bus-stops-panel="${esc(trip.tripId)}" hidden>
              ${stopsHtml}
            </div>
          </article>
        `;
      }).join('');
    } catch (_) {
      busesEl.innerHTML = '<div class="bus-empty-box">Unable to query Balasore bus schedules right now.</div>';
    }
  }

  function initBusScheduleFinder() {
    const originSel = document.getElementById('busOriginSelect');
    const destSel = document.getElementById('busDestSelect');
    const swapBtn = document.getElementById('busSwapHubsBtn');
    const searchInput = document.getElementById('busScheduleSearchInput');
    const typeSel = document.getElementById('busTypeSelect');
    const windowChips = document.getElementById('busTimeWindowChips');
    const popularHost = document.getElementById('busPopularCorridors');
    const busesEl = document.getElementById('blsBusesList');

    if (originSel) {
      originSel.addEventListener('change', () => {
        busScheduleState.from = originSel.value;
        if (busScheduleState.from && busScheduleState.from === busScheduleState.to) {
          busScheduleState.to = '';
          if (destSel) destSel.value = '';
        }
        searchBusSchedules();
      });
    }
    if (destSel) {
      destSel.addEventListener('change', () => {
        busScheduleState.to = destSel.value;
        if (busScheduleState.to && busScheduleState.to === busScheduleState.from) {
          busScheduleState.from = '';
          if (originSel) originSel.value = '';
        }
        searchBusSchedules();
      });
    }
    if (swapBtn) {
      swapBtn.addEventListener('click', () => {
        const prevFrom = busScheduleState.from;
        busScheduleState.from = busScheduleState.to;
        busScheduleState.to = prevFrom;
        if (originSel) originSel.value = busScheduleState.from;
        if (destSel) destSel.value = busScheduleState.to;
        searchBusSchedules();
      });
    }
    if (searchInput) {
      searchInput.addEventListener('input', () => {
        busScheduleState.q = searchInput.value.trim();
        clearTimeout(busSearchDebounce);
        busSearchDebounce = setTimeout(searchBusSchedules, 180);
      });
    }
    if (typeSel) {
      typeSel.addEventListener('change', () => {
        busScheduleState.busType = typeSel.value || 'ALL';
        searchBusSchedules();
      });
    }
    if (windowChips) {
      windowChips.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-bus-window]');
        if (!btn) return;
        busScheduleState.timeWindow = btn.dataset.busWindow || 'ALL';
        windowChips.querySelectorAll('.chip').forEach((c) => c.classList.toggle('active', c === btn));
        searchBusSchedules();
      });
    }
    if (popularHost) {
      popularHost.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-bus-pop-from]');
        if (!btn) return;
        busScheduleState.from = btn.dataset.busPopFrom || '';
        busScheduleState.to = btn.dataset.busPopTo || '';
        busScheduleState.q = '';
        if (originSel) originSel.value = busScheduleState.from;
        if (destSel) destSel.value = busScheduleState.to;
        if (searchInput) searchInput.value = '';
        searchBusSchedules();
      });
    }
    if (busesEl) {
      busesEl.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-toggle-bus-stops]');
        if (!btn) return;
        const tripId = btn.dataset.toggleBusStops;
        const panel = busesEl.querySelector(`.bus-stops-timeline[data-bus-stops-panel="${CSS.escape(tripId)}"]`);
        if (!panel) return;
        panel.hidden = !panel.hidden;
        btn.setAttribute('aria-expanded', panel.hidden ? 'false' : 'true');
        btn.textContent = panel.hidden ? 'Stop timings ▾' : 'Hide stops ▴';
      });
    }
  }

  async function loadTransitAndEmergency() {
    const trainsEl = document.getElementById('blsTrainsList');

    try {
      const res = await fetch('/api/transit/balasore');
      const transit = await res.json();
      if (trainsEl) {
        trainsEl.innerHTML = (transit.trains || []).map((t) => `
          <div class="transit-row">
            <div class="transit-row-head">
              <span>${esc(t.number)} • ${esc(t.name)}</span>
              <span class="badge">${esc(t.platform)}</span>
            </div>
            <div style="color:#475569;margin-top:3px;">${esc(t.direction)} • Arr ${esc(t.arrivalIst)} / Dep ${esc(t.departureIst)} (${esc(t.frequency)})</div>
          </div>
        `).join('');
      }
      if (Array.isArray(transit.hubs)) {
        populateBusHubSelectors(transit.hubs, transit.popularCorridors);
      }
    } catch (_) {}

    await searchBusSchedules();

    try {
      const emRes = await fetch('/api/emergency/balasore');
      const emData = await emRes.json();
      try {
        window.localStorage.setItem(EMERGENCY_CACHE_KEY, JSON.stringify(emData));
      } catch (_) {}
      renderEmergencyData(emData);
    } catch (_) {
      try {
        const cached = JSON.parse(window.localStorage.getItem(EMERGENCY_CACHE_KEY) || 'null');
        if (cached) renderEmergencyData(cached);
      } catch (_) {}
    }
  }

  // =========================================================================
  // 6. Local Festivals & Weekly Haat Calendar (with .ics download)
  // =========================================================================
  let activeEventType = 'ALL';
  let loadedEvents = [];

  function downloadIcsReminder(evtObj) {
    const startCompact = String(evtObj.isoStartDate || '2026-12-18').replace(/-/g, '');
    const endCompact = String(evtObj.isoEndDate || evtObj.isoStartDate || '2026-12-18').replace(/-/g, '');
    const sanitizeIcs = (s) => String(s || '').replace(/[\r\n,;]/g, ' ').trim();
    const ics = [
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//Baleshwar360//Balasore Events//EN',
      'BEGIN:VEVENT',
      `UID:${sanitizeIcs(evtObj.id)}@baleshwar360.local`,
      `DTSTART;VALUE=DATE:${startCompact}`,
      `DTEND;VALUE=DATE:${endCompact}`,
      `SUMMARY:${sanitizeIcs(evtObj.title)}`,
      `LOCATION:${sanitizeIcs(evtObj.venue)}`,
      `DESCRIPTION:${sanitizeIcs(evtObj.description)}`,
      'END:VEVENT',
      'END:VCALENDAR',
    ].join('\r\n');

    const blob = new Blob([ics], { type: 'text/calendar;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${evtObj.id || 'balasore-event'}.ics`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  async function loadEventsCalendar(type = activeEventType) {
    activeEventType = type;
    const grid = document.getElementById('eventsCalendarGrid');
    if (!grid) return;

    try {
      const res = await fetch(`/api/events/balasore?type=${encodeURIComponent(type)}`);
      const data = await res.json();
      loadedEvents = Array.isArray(data.events) ? data.events : [];

      grid.innerHTML = loadedEvents.map((ev) => {
        const title = isOdia() && ev.odiaTitle ? ev.odiaTitle : ev.title;
        const mapsUrl = safeUrl(`https://www.openstreetmap.org/?mlat=${encodeURIComponent(ev.latitude)}&mlon=${encodeURIComponent(ev.longitude)}#map=14/${encodeURIComponent(ev.latitude)}/${encodeURIComponent(ev.longitude)}`);
        return `
          <article class="event-card">
            <span class="event-type-pill ${esc(ev.type)}">${esc(ev.type)}</span>
            <h3 style="margin:2px 0;font-size:0.95rem;">${esc(title)}</h3>
            <div style="font-size:0.78rem;font-weight:700;color:#0369a1;">${esc(ev.scheduleLabel)}</div>
            <div style="font-size:0.78rem;color:#475569;">${esc(ev.venue)}</div>
            <p style="margin:2px 0 0;font-size:0.8rem;color:#475569;">${esc(ev.description)}</p>
            <div class="event-card-actions">
              <button type="button" class="secondary-action-btn" data-ics-id="${esc(ev.id)}">${esc(tr('addToCalendar'))}</button>
              <a class="secondary-action-btn" style="text-decoration:none;" href="${esc(mapsUrl)}" target="_blank" rel="noopener noreferrer">${esc(tr('directions'))}</a>
            </div>
          </article>
        `;
      }).join('');
    } catch (_) {
      grid.innerHTML = '<div class="news-empty"><p>Unable to load events calendar right now.</p></div>';
    }
  }

  function initEventsCalendar() {
    const chips = document.getElementById('eventTypeChips');
    const grid = document.getElementById('eventsCalendarGrid');
    if (chips) {
      chips.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-event-type]');
        if (!btn) return;
        chips.querySelectorAll('.chip').forEach((c) => c.classList.toggle('active', c === btn));
        loadEventsCalendar(btn.dataset.eventType || 'ALL');
      });
    }
    if (grid) {
      grid.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-ics-id]');
        if (!btn) return;
        const found = loadedEvents.find((ev) => ev.id === btn.dataset.icsId);
        if (found) downloadIcsReminder(found);
      });
    }
    loadEventsCalendar('ALL');
  }

  // =========================================================================
  // 8. Weather Details Card Component (Humidity, Wind Compass & 7-Day Grid)
  // =========================================================================
  let latestWeatherPayload = null;
  let weatherTempUnit = 'C';
  let selectedForecastIndex = 0;

  function formatTempValue(tempC) {
    const num = Number(tempC);
    if (!Number.isFinite(num)) return '--';
    if (weatherTempUnit === 'F') {
      return `${Math.round((num * 9) / 5 + 32)}°F`;
    }
    return `${Math.round(num)}°C`;
  }

  function getHumidityComfort(pct) {
    if (pct >= 80) return { label: isOdia() ? 'ଅଧିକ ଆର୍ଦ୍ର' : 'High Coastal Humidity', cls: 'humid', note: 'Sultry Bay of Bengal air — stay hydrated outdoors.' };
    if (pct >= 60) return { label: isOdia() ? 'ଉପକୂଳୀୟ ଆର୍ଦ୍ର' : 'Coastal Humid', cls: '', note: 'Typical pleasant coastal moisture across Balasore.' };
    return { label: isOdia() ? 'ଆରାମଦାୟକ' : 'Comfortable', cls: 'comfort', note: 'Dry and crisp air ideal for outdoor travel.' };
  }

  function getWindOriginNote(cardinal) {
    const dir = String(cardinal || 'SE').toUpperCase();
    if (dir.includes('E') || dir === 'SE' || dir === 'SSE') return 'Onshore Bay of Bengal sea breeze';
    if (dir.includes('W')) return 'Inland breeze from Nilagiri hills';
    if (dir.includes('N')) return 'Northerly coastal airflow';
    return 'Southerly Bay of Bengal flow';
  }

  function buildWeatherIconSvg(iconKey) {
    switch (iconKey) {
      case 'clear':
        return '<svg viewBox="0 0 36 36" width="32" height="32" aria-hidden="true"><circle cx="18" cy="18" r="7" fill="#f59e0b"/><g stroke="#f59e0b" stroke-width="2.2" stroke-linecap="round"><line x1="18" y1="4" x2="18" y2="8"/><line x1="18" y1="28" x2="18" y2="32"/><line x1="4" y1="18" x2="8" y2="18"/><line x1="28" y1="18" x2="32" y2="18"/><line x1="8.2" y1="8.2" x2="11" y2="11"/><line x1="25" y1="25" x2="27.8" y2="27.8"/><line x1="27.8" y1="8.2" x2="25" y2="11"/><line x1="11" y1="25" x2="8.2" y2="27.8"/></g></svg>';
      case 'rain':
      case 'heavy_rain':
        return '<svg viewBox="0 0 36 36" width="32" height="32" aria-hidden="true"><path d="M11 22h15a5 5 0 0 0 .6-9.96A7 7 0 0 0 13 11a5.5 5.5 0 0 0-2 11z" fill="#64748b"/><g stroke="#0284c7" stroke-width="2.2" stroke-linecap="round"><line x1="13" y1="25" x2="11.5" y2="30"/><line x1="18.5" y1="25" x2="17" y2="31"/><line x1="24" y1="25" x2="22.5" y2="30"/></g></svg>';
      case 'storm':
        return '<svg viewBox="0 0 36 36" width="32" height="32" aria-hidden="true"><path d="M10.5 21h15a5 5 0 0 0 .6-9.96A7 7 0 0 0 12.5 10a5.5 5.5 0 0 0-2 11z" fill="#475569"/><polygon points="18,21 14,27 18,27 16,33 23,25 19,25 21,21" fill="#f59e0b"/></svg>';
      case 'fog':
        return '<svg viewBox="0 0 36 36" width="32" height="32" aria-hidden="true"><path d="M11 20h14a4.5 4.5 0 0 0 .5-8.97A6.5 6.5 0 0 0 12.8 10a5 5 0 0 0-1.8 10z" fill="#94a3b8"/><g stroke="#64748b" stroke-width="2" stroke-linecap="round"><line x1="8" y1="24" x2="28" y2="24"/><line x1="11" y1="28.5" x2="25" y2="28.5"/></g></svg>';
      default:
        return '<svg viewBox="0 0 36 36" width="32" height="32" aria-hidden="true"><circle cx="14" cy="14" r="5.5" fill="#f59e0b"/><path d="M13 25h14a4.5 4.5 0 0 0 .5-8.97A6.2 6.2 0 0 0 15.2 15a5 5 0 0 0-2.2 10z" fill="#38bdf8"/></svg>';
    }
  }

  function renderWeatherDetailsCard(weatherPayload) {
    const card = document.getElementById('weatherDetailsCard');
    const humidityEl = document.getElementById('weatherHumidityPanel');
    const windEl = document.getElementById('weatherWindCompass');
    const gridEl = document.getElementById('weatherSevenDayGrid');
    const badgeEl = document.getElementById('weatherDetailsBadge');
    const bannerEl = document.getElementById('weatherSelectedDayBanner');
    if (!card || !humidityEl || !windEl || !gridEl) return;

    latestWeatherPayload = weatherPayload || latestWeatherPayload;
    const w = latestWeatherPayload;
    if (!w) return;

    const humidity = Math.max(0, Math.min(100, Math.round(Number(w.humidityPercent ?? 74))));
    const comfort = getHumidityComfort(humidity);
    const radius = 32;
    const circumference = 2 * Math.PI * radius;
    const dashOffset = circumference * (1 - humidity / 100);

    humidityEl.innerHTML = `
      <div class="wd-gauge-wrap" aria-hidden="true">
        <svg viewBox="0 0 80 80" width="78" height="78">
          <circle cx="40" cy="40" r="${radius}" fill="none" stroke="#e2e8f0" stroke-width="7" />
          <circle cx="40" cy="40" r="${radius}" fill="none" stroke="#0284c7" stroke-width="7" stroke-linecap="round"
            stroke-dasharray="${circumference.toFixed(1)}" stroke-dashoffset="${dashOffset.toFixed(1)}"
            transform="rotate(-90 40 40)" />
          <text x="40" y="44" text-anchor="middle" font-size="15" font-weight="800" fill="#0f172a">${humidity}%</text>
        </svg>
      </div>
      <div class="wd-panel-body">
        <div class="wd-panel-kicker">${esc(tr('humidityLabel'))}</div>
        <div class="wd-panel-primary">${humidity}%</div>
        <span class="wd-comfort-pill ${esc(comfort.cls)}">${esc(comfort.label)}</span>
        <div class="wd-humidity-bar-track"><div class="wd-humidity-bar-fill" style="width:${humidity}%;"></div></div>
        <div class="wd-panel-sub">${esc(comfort.note)}</div>
      </div>
    `;

    const windDeg = Number.isFinite(Number(w.windDirectionDeg))
      ? ((Math.round(Number(w.windDirectionDeg)) % 360) + 360) % 360
      : 135;
    const windCardinal = w.windDirectionCardinal || 'SE';
    const windSpeed = Number(w.windSpeedKmh ?? 14).toFixed(1);
    const windGusts = w.windGustsKmh != null ? Number(w.windGustsKmh).toFixed(1) : null;

    windEl.innerHTML = `
      <div class="wd-compass-wrap" aria-hidden="true">
        <svg viewBox="0 0 84 84" width="80" height="80">
          <circle cx="42" cy="42" r="37" fill="#f8fafc" stroke="#cbd5e1" stroke-width="2" />
          <circle cx="42" cy="42" r="26" fill="none" stroke="#e2e8f0" stroke-width="1" stroke-dasharray="2 3" />
          <text x="42" y="14" text-anchor="middle" font-size="9" font-weight="800" fill="#0369a1">N</text>
          <text x="72" y="45" text-anchor="middle" font-size="9" font-weight="700" fill="#64748b">E</text>
          <text x="42" y="76" text-anchor="middle" font-size="9" font-weight="700" fill="#64748b">S</text>
          <text x="12" y="45" text-anchor="middle" font-size="9" font-weight="700" fill="#64748b">W</text>
          <g transform="rotate(${windDeg} 42 42)">
            <polygon points="42,16 47,42 42,37 37,42" fill="#0284c7" />
            <polygon points="42,66 46,44 42,48 38,44" fill="#94a3b8" />
          </g>
          <circle cx="42" cy="42" r="3.5" fill="#0f172a" />
        </svg>
      </div>
      <div class="wd-panel-body">
        <div class="wd-panel-kicker">${esc(tr('windDirectionLabel'))}</div>
        <div class="wd-panel-primary">${esc(windCardinal)} <span style="font-size:0.95rem;font-weight:700;color:#475569;">(${windDeg}°)</span></div>
        <div class="wd-panel-sub"><strong>${esc(windSpeed)} km/h</strong>${windGusts ? ` • Gusts ${esc(windGusts)} km/h` : ''}</div>
        <div class="wd-panel-sub">${esc(getWindOriginNote(windCardinal))}</div>
      </div>
    `;

    const days = Array.isArray(w.dailyForecast) ? w.dailyForecast.slice(0, 7) : [];
    if (badgeEl) {
      badgeEl.textContent = days.length ? `${days.length}-Day • ${w.provider || 'Live API'}` : (w.provider || 'Live API');
    }

    if (!days.length) {
      gridEl.innerHTML = '<div class="news-empty"><p>7-day forecast data is currently syncing from the weather API.</p></div>';
      if (bannerEl) bannerEl.hidden = true;
      return;
    }

    if (selectedForecastIndex >= days.length) selectedForecastIndex = 0;

    const weekMin = Math.min(...days.map((d) => Number(d.tempMinC ?? 20)));
    const weekMax = Math.max(...days.map((d) => Number(d.tempMaxC ?? 34)));
    const span = Math.max(1, weekMax - weekMin);

    gridEl.innerHTML = days.map((day, idx) => {
      const lo = Number(day.tempMinC ?? weekMin);
      const hi = Number(day.tempMaxC ?? weekMax);
      const leftPct = Math.max(0, Math.min(88, ((lo - weekMin) / span) * 100));
      const widthPct = Math.max(12, Math.min(100 - leftPct, ((hi - lo) / span) * 100));
      const isSelected = idx === selectedForecastIndex;
      const cls = `wd-day-tile${day.isToday ? ' today' : ''}${isSelected ? ' selected' : ''}`;
      return `
        <button type="button" class="${cls}" data-forecast-idx="${idx}" aria-pressed="${isSelected ? 'true' : 'false'}">
          <div class="wd-day-name">${esc(day.dayName)}</div>
          <div class="wd-day-date">${esc(day.shortDate)}</div>
          <div class="wd-day-icon">${buildWeatherIconSvg(day.iconKey)}</div>
          <div class="wd-day-cond">${esc(day.condition)}</div>
          <div class="wd-temp-row">
            <span class="wd-temp-hi">${esc(formatTempValue(hi))}</span>
            <span class="wd-temp-lo">${esc(formatTempValue(lo))}</span>
          </div>
          <div class="wd-range-track" aria-hidden="true">
            <div class="wd-range-fill" style="left:${leftPct.toFixed(1)}%;width:${widthPct.toFixed(1)}%;"></div>
          </div>
          <div class="wd-day-meta">
            <span>💧 ${esc(day.precipProbabilityPercent ?? 0)}%</span>
            <span class="wd-day-wind">↗ ${esc(day.windDirectionCardinal || windCardinal)}</span>
          </div>
        </button>
      `;
    }).join('');

    const activeDay = days[selectedForecastIndex];
    if (bannerEl && activeDay) {
      bannerEl.hidden = false;
      bannerEl.innerHTML = `
        <div><strong>${esc(activeDay.dayName)} (${esc(activeDay.shortDate)})</strong> — ${esc(activeDay.condition)}</div>
        <div>High <strong>${esc(formatTempValue(activeDay.tempMaxC))}</strong> / Low <strong>${esc(formatTempValue(activeDay.tempMinC))}</strong> • Humidity <strong>${esc(activeDay.humidityPercent ?? humidity)}%</strong> • Wind <strong>${esc(activeDay.windSpeedMaxKmh ?? windSpeed)} km/h ${esc(activeDay.windDirectionCardinal || windCardinal)}</strong> • Rain <strong>${esc(activeDay.precipProbabilityPercent ?? 0)}%</strong></div>
      `;
    }
  }

  function initWeatherDetailsCard() {
    const unitToggle = document.getElementById('weatherDetailsUnitToggle');
    const gridEl = document.getElementById('weatherSevenDayGrid');
    if (unitToggle) {
      unitToggle.addEventListener('click', (e) => {
        const btn = e.target.closest('button[data-temp-unit]');
        if (!btn) return;
        weatherTempUnit = btn.dataset.tempUnit === 'F' ? 'F' : 'C';
        unitToggle.querySelectorAll('button[data-temp-unit]').forEach((b) => {
          const active = b.dataset.tempUnit === weatherTempUnit;
          b.classList.toggle('active', active);
          b.setAttribute('aria-pressed', active ? 'true' : 'false');
        });
        renderWeatherDetailsCard(latestWeatherPayload);
      });
    }
    if (gridEl) {
      gridEl.addEventListener('click', (e) => {
        const tile = e.target.closest('button[data-forecast-idx]');
        if (!tile) return;
        selectedForecastIndex = Number(tile.dataset.forecastIdx) || 0;
        renderWeatherDetailsCard(latestWeatherPayload);
      });
    }
  }

  window.BaleshwarWeatherDetails = {
    updateFromWeather: renderWeatherDetailsCard,
  };

  // Re-render dynamic localized views when language switches
  window.addEventListener('baleshwar:langchange', () => {
    if (latestWeatherPayload) {
      renderWeatherDetailsCard(latestWeatherPayload);
    }
    if (latestWalkPlanner) {
      renderWalkPlannerBanner({ walkPlanner: latestWalkPlanner, solarEvents: latestSolarEvents });
    }
    loadNearbyRadar();
    loadItinerary(activeItineraryPreset);
    loadCivicReports();
    loadTransitAndEmergency();
    loadEventsCalendar(activeEventType);
  });

  // =========================================================================
  // 9. Automated Severe Weather & Heavy Rainfall Push Alert Stream (SSE)
  // =========================================================================
  let weatherAlertStream = null;
  let weatherPushSubId = null;

  try {
    weatherPushSubId = window.localStorage.getItem('baleshwar360_weather_push_sub_id');
  } catch (_) {}

  function connectWeatherAlertStream(statusEl) {
    if (weatherAlertStream || typeof window.EventSource !== 'function') return;
    try {
      weatherAlertStream = new window.EventSource('/api/alerts/stream');
      weatherAlertStream.addEventListener('weather-alert', (evt) => {
        try {
          const alertObj = JSON.parse(evt.data);
          if (statusEl) {
            statusEl.textContent = `LIVE ALERT (${alertObj.severity}): ${alertObj.title} — ${alertObj.message}`;
          }
          if (typeof window.Notification === 'function' && window.Notification.permission === 'granted') {
            new window.Notification(`Balasore Weather Alert: ${alertObj.title}`, {
              body: alertObj.message,
            });
          }
        } catch (_) {}
      });
    } catch (_) {}
  }

  function initWeatherPushAlerts() {
    const bar = document.getElementById('weatherPushAlertBar');
    const enableBtn = document.getElementById('enableWeatherPushBtn');
    const checkBtn = document.getElementById('checkWeatherAlertNowBtn');
    const statusEl = document.getElementById('weatherPushStatusText');
    if (!bar || !enableBtn) return;

    const syncUi = (subscribed, note) => {
      bar.classList.toggle('subscribed', subscribed);
      enableBtn.setAttribute('aria-pressed', subscribed ? 'true' : 'false');
      enableBtn.textContent = subscribed ? 'Push Alerts Active ✓' : tr('enableWeatherPush');
      if (note && statusEl) statusEl.textContent = note;
    };

    if (weatherPushSubId) {
      syncUi(true, 'Connected to real-time severe weather & heavy rainfall push stream.');
      connectWeatherAlertStream(statusEl);
    }

    enableBtn.addEventListener('click', async () => {
      if (weatherPushSubId) {
        try {
          await fetch(`/api/alerts/subscriptions/${encodeURIComponent(weatherPushSubId)}`, { method: 'DELETE' });
        } catch (_) {}
        weatherPushSubId = null;
        try { window.localStorage.removeItem('baleshwar360_weather_push_sub_id'); } catch (_) {}
        if (weatherAlertStream) {
          weatherAlertStream.close();
          weatherAlertStream = null;
        }
        syncUi(false, 'Push alerts paused. Click to re-enable severe weather & heavy rainfall warnings.');
        return;
      }

      if (typeof window.Notification === 'function' && window.Notification.permission === 'default') {
        try { await window.Notification.requestPermission(); } catch (_) {}
      }

      try {
        const res = await fetch('/api/alerts/subscriptions', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            subscriberName: 'Balasore Dashboard User',
            channel: 'SSE',
            minSeverity: 'WARNING',
            rainThresholdMmH: 15,
          }),
        });
        const json = await res.json();
        if (res.ok && json.subscription) {
          weatherPushSubId = json.subscription.id;
          try { window.localStorage.setItem('baleshwar360_weather_push_sub_id', weatherPushSubId); } catch (_) {}
          connectWeatherAlertStream(statusEl);
          syncUi(true, 'Subscribed to live Balasore severe weather & heavy rainfall push alerts.');
        }
      } catch (_) {
        if (statusEl) statusEl.textContent = 'Could not register push subscription right now.';
      }
    });

    if (checkBtn) {
      checkBtn.addEventListener('click', async () => {
        if (statusEl) statusEl.textContent = 'Checking Balasore weather & rainfall thresholds…';
        try {
          const res = await fetch('/api/alerts/weather/check', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ forceNotify: false }),
          });
          const json = await res.json();
          if (json.dispatched && json.alert) {
            if (statusEl) statusEl.textContent = `Alert Dispatched (${json.alert.severity}): ${json.alert.title}`;
          } else if (json.deduplicated) {
            if (statusEl) statusEl.textContent = `Active warning already dispatched recently: ${json.alert?.title || ''}`;
          } else {
            if (statusEl) statusEl.textContent = `All clear — ${json.alert?.advisory || 'No severe weather or heavy rainfall warnings active.'}`;
          }
        } catch (_) {
          if (statusEl) statusEl.textContent = 'Unable to run live weather check right now.';
        }
      });
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    initWeatherDetailsCard();
    initWeatherPushAlerts();
    initNearbyRadar();
    initItineraryBuilder();
    initCivicEye();
    initBusScheduleFinder();
    loadTransitAndEmergency();
    initEventsCalendar();
  });
})();
