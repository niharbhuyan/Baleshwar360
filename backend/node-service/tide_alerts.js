'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { URL } = require('node:url');
const { DatabaseSync } = require('node:sqlite');
const { VALID_CHANNELS, validateSafeWebhookUrl } = require('./weather_alerts');

const VALID_TIDE_TYPES = Object.freeze(['HIGH_TIDE', 'LOW_TIDE']);
const DEEP_RECESSION_WALK_THRESHOLD_KM = 3.5;
const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;

function formatIstClock(ms) {
  const ist = new Date(ms + IST_OFFSET_MS);
  const h24 = ist.getUTCHours();
  const min = ist.getUTCMinutes();
  const ampm = h24 >= 12 ? 'PM' : 'AM';
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return `${String(h12).padStart(2, '0')}:${String(min).padStart(2, '0')} ${ampm}`;
}

function validateTideSubscriptionInput(input) {
  const errors = [];
  const raw = input && typeof input === 'object' ? input : {};
  const channel = String(raw.channel || 'SSE').trim().toUpperCase();
  if (!VALID_CHANNELS.includes(channel)) {
    errors.push(`channel must be one of: ${VALID_CHANNELS.join(', ')}`);
  }

  const subscriberName = String(raw.subscriberName || 'Chandipur Visitor').trim().slice(0, 80) || 'Chandipur Visitor';
  const notifyHighTide = raw.notifyHighTide === undefined ? true : Boolean(raw.notifyHighTide);
  const notifyLowTide = raw.notifyLowTide === undefined ? true : Boolean(raw.notifyLowTide);
  if (!notifyHighTide && !notifyLowTide) {
    errors.push('At least one of notifyHighTide or notifyLowTide must be true');
  }

  const leadMinutesRaw = raw.leadMinutes == null || raw.leadMinutes === '' ? 30 : Number(raw.leadMinutes);
  if (!Number.isFinite(leadMinutesRaw) || leadMinutesRaw < 5 || leadMinutesRaw > 120) {
    errors.push('leadMinutes must be a number between 5 and 120');
  }

  let deviceToken = '';
  let webhookUrl = '';
  if (channel === 'FCM') {
    deviceToken = String(raw.deviceToken || '').trim();
    if (deviceToken.length < 16 || deviceToken.length > 512) {
      errors.push('deviceToken is required for FCM subscriptions (16-512 chars)');
    }
  } else if (channel === 'WEBHOOK') {
    const urlCheck = validateSafeWebhookUrl(raw.webhookUrl);
    if (!urlCheck.ok) {
      errors.push(urlCheck.error);
    } else {
      webhookUrl = urlCheck.url;
    }
  }

  if (errors.length > 0) {
    return { ok: false, errors };
  }

  return {
    ok: true,
    data: {
      subscriberName,
      channel,
      deviceToken,
      webhookUrl,
      notifyHighTide,
      notifyLowTide,
      leadMinutes: Math.round(leadMinutesRaw),
    },
  };
}

function redactTideSubscriptionRow(row) {
  return {
    id: row.id,
    subscriberName: row.subscriber_name,
    channel: row.channel,
    targetPreview:
      row.channel === 'FCM'
        ? `${row.device_token.slice(0, 6)}…${row.device_token.slice(-4)}`
        : row.channel === 'WEBHOOK'
        ? (() => {
            try {
              const u = new URL(row.webhook_url);
              return `${u.origin}${u.pathname.slice(0, 24)}`;
            } catch (_) {
              return 'https://***';
            }
          })()
        : 'Live Browser / SSE Stream',
    notifyHighTide: Boolean(row.notify_high_tide),
    notifyLowTide: Boolean(row.notify_low_tide),
    leadMinutes: Number(row.lead_minutes || 30),
    active: Boolean(row.active),
    createdAt: row.created_at,
  };
}

/**
 * Pure schedule evaluator for Chandipur Beach 30-minute High Tide and Low Tide reminders.
 * Returns upcoming reminder schedule plus any events currently inside the lead window.
 */
function evaluateChandipurTideReminders(tidesPayload, { nowMs = Date.now(), defaultLeadMinutes = 30 } = {}) {
  const safeLead = Math.max(5, Math.min(120, Math.round(Number(defaultLeadMinutes) || 30)));
  const leadMs = safeLead * 60 * 1000;
  const extrema = Array.isArray(tidesPayload?.extrema) ? tidesPayload.extrema : [];
  const nextHigh = extrema.find((e) => e.type === 'HIGH' && Number(e.timestampMs) > nowMs) || tidesPayload?.nextHighTide || null;
  const nextLow = extrema.find((e) => e.type === 'LOW' && Number(e.timestampMs) > nowMs) || tidesPayload?.nextLowTide || null;

  const buildScheduleItem = (ev, tideType) => {
    if (!ev || !Number.isFinite(Number(ev.timestampMs))) return null;
    const eventMs = Number(ev.timestampMs);
    const triggerMs = eventMs - leadMs;
    const minutesRemaining = Math.max(0, Math.round((eventMs - nowMs) / 60000));
    const minutesUntilTrigger = Math.max(0, Math.round((triggerMs - nowMs) / 60000));
    const isDueNow = minutesRemaining > 0 && minutesRemaining <= safeLead;
    const isHigh = tideType === 'HIGH_TIDE';
    const heightMeters = Number(ev.heightMeters || (isHigh ? 4.4 : 0.7));
    const recessionKm = Number(ev.recessionKm || (isHigh ? 0.2 : 4.2));

    const title = isHigh
      ? `Chandipur High Tide in ${minutesRemaining} Min — Return to Shore`
      : `Chandipur Low Tide in ${minutesRemaining} Min — Safe Walk Window`;
    const message = isHigh
      ? `Bay of Bengal high tide peaks at ${ev.time12} IST (~${heightMeters.toFixed(1)}m). Begin walking back to Chandipur promenade now before water reclaims the seabed.`
      : `Chandipur Vanishing Sea reaches low tide at ${ev.time12} IST (~${recessionKm.toFixed(1)} km exposed seabed). Ideal safe seabed walk window ahead!`;

    return {
      tideType,
      eventKey: `${tideType}_${ev.timestampIso}`,
      label: isHigh ? 'High Tide' : 'Low Tide',
      eventMs,
      eventIso: ev.timestampIso,
      eventTime12: ev.time12,
      eventDayLabel: ev.dayLabel || 'Today',
      triggerMs,
      triggerIso: new Date(triggerMs).toISOString(),
      triggerTime12: formatIstClock(triggerMs),
      leadMinutes: safeLead,
      minutesRemaining,
      minutesUntilTrigger,
      isDueNow,
      heightMeters,
      recessionKm,
      title,
      message,
    };
  };

  const nextHighReminder = buildScheduleItem(nextHigh, 'HIGH_TIDE');
  const nextLowReminder = buildScheduleItem(nextLow, 'LOW_TIDE');

  let deepRecessionWalkAlert = null;
  const currentReading = tidesPayload && tidesPayload.current && typeof tidesPayload.current === 'object'
    ? tidesPayload.current
    : null;
  const currentRecessionKm = currentReading && Number.isFinite(Number(currentReading.recessionKm))
    ? Number(currentReading.recessionKm)
    : 0;
  const currentHeightMeters = currentReading && Number.isFinite(Number(currentReading.heightMeters))
    ? Number(currentReading.heightMeters)
    : 1.0;

  if (currentRecessionKm > DEEP_RECESSION_WALK_THRESHOLD_KM && currentHeightMeters <= 1.65) {
    const cycleBucket = Math.floor(nowMs / (3 * 60 * 60 * 1000));
    const eventTime12 = formatIstClock(nowMs);
    const eventIso = new Date(nowMs).toISOString();
    deepRecessionWalkAlert = {
      tideType: 'LOW_TIDE',
      triggerReason: 'RECESSION_EXCEEDS_3_5_KM',
      thresholdKm: DEEP_RECESSION_WALK_THRESHOLD_KM,
      eventKey: `LOW_TIDE_DEEP_RECESSION_${cycleBucket}`,
      label: 'Low Tide Walk Window (>3.5 km)',
      eventMs: nowMs,
      eventIso,
      eventTime12,
      eventDayLabel: 'Now',
      triggerMs: nowMs,
      triggerIso: eventIso,
      triggerTime12: eventTime12,
      leadMinutes: 0,
      minutesRemaining: 0,
      minutesUntilTrigger: 0,
      isDueNow: true,
      heightMeters: currentHeightMeters,
      recessionKm: currentRecessionKm,
      title: `Chandipur Seabed Walk Open: ${currentRecessionKm.toFixed(1)} km Receded (>3.5 km)`,
      message: `Bay of Bengal sea at Chandipur has receded ${currentRecessionKm.toFixed(1)} km offshore (${currentHeightMeters.toFixed(2)}m water level). Safe low-tide seabed walk window is open—stay within safety markers and return before high tide.`,
    };
  }

  const dueReminders = [deepRecessionWalkAlert, nextLowReminder, nextHighReminder]
    .filter((item) => item && item.isDueNow)
    .sort((a, b) => a.eventMs - b.eventMs);

  return {
    location: 'Chandipur-on-Sea, Balasore',
    leadMinutes: safeLead,
    recessionThresholdKm: DEEP_RECESSION_WALK_THRESHOLD_KM,
    evaluatedAt: new Date(nowMs).toISOString(),
    nextHighTideReminder: nextHighReminder,
    nextLowTideReminder: nextLowReminder,
    deepRecessionWalkAlert,
    dueReminders,
  };
}

/**
 * Automated SQLite-backed push notification service for Chandipur Beach
 * 30-minute High Tide and Low Tide reminders (SSE, FCM, HTTPS Webhook).
 */
function createTideReminderService({
  dbPath = ':memory:',
  tidesFetcher,
  fetchImpl = fetch,
  defaultLeadMinutes = 30,
  fcmServerKey = () => (process.env.FCM_SERVER_KEY || '').trim(),
} = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  const schemaSql = fs.readFileSync(path.join(__dirname, 'schema', 'tide_alerts.sql'), 'utf8');
  db.exec(schemaSql);

  const sseClients = new Set();
  let schedulerTimer = null;
  let lastCheckedAt = null;
  let lastEvaluation = null;
  let totalChecks = 0;

  const insertSubStmt = db.prepare(`
    INSERT INTO tide_alert_subscriptions (
      id, subscriber_name, channel, device_token, webhook_url,
      notify_high_tide, notify_low_tide, lead_minutes, active, created_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?)
  `);
  const listSubsStmt = db.prepare(`
    SELECT * FROM tide_alert_subscriptions WHERE active = 1 ORDER BY created_at DESC
  `);
  const deleteSubStmt = db.prepare(`
    DELETE FROM tide_alert_subscriptions WHERE id = ?
  `);
  const insertHistoryStmt = db.prepare(`
    INSERT INTO tide_alert_history (
      id, event_key, tide_type, event_iso, event_time_12, lead_minutes,
      minutes_remaining, height_meters, recession_km, title, message,
      recipients_notified, delivery_summary_json, triggered_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const findEventHistoryStmt = db.prepare(`
    SELECT id, triggered_at FROM tide_alert_history WHERE event_key = ? LIMIT 1
  `);
  const listHistoryStmt = db.prepare(`
    SELECT * FROM tide_alert_history ORDER BY triggered_at DESC LIMIT ?
  `);

  function addSubscription(input) {
    const check = validateTideSubscriptionInput(input);
    if (!check.ok) {
      const err = new Error('Invalid tide reminder subscription');
      err.statusCode = 400;
      err.details = check.errors;
      throw err;
    }
    const id = `tsub_${crypto.randomBytes(6).toString('hex')}`;
    const createdAt = new Date().toISOString();
    const d = check.data;
    insertSubStmt.run(
      id,
      d.subscriberName,
      d.channel,
      d.deviceToken,
      d.webhookUrl,
      d.notifyHighTide ? 1 : 0,
      d.notifyLowTide ? 1 : 0,
      d.leadMinutes,
      createdAt
    );
    return redactTideSubscriptionRow({
      id,
      subscriber_name: d.subscriberName,
      channel: d.channel,
      device_token: d.deviceToken,
      webhook_url: d.webhookUrl,
      notify_high_tide: d.notifyHighTide ? 1 : 0,
      notify_low_tide: d.notifyLowTide ? 1 : 0,
      lead_minutes: d.leadMinutes,
      active: 1,
      created_at: createdAt,
    });
  }

  function listSubscriptions() {
    return listSubsStmt.all().map(redactTideSubscriptionRow);
  }

  function removeSubscription(id) {
    const res = deleteSubStmt.run(String(id || ''));
    return Number(res.changes || 0) > 0;
  }

  function getHistory(limit = 20) {
    const capped = Math.max(1, Math.min(100, Math.round(Number(limit) || 20)));
    return listHistoryStmt.all(capped).map((row) => {
      let deliverySummary = {};
      try {
        deliverySummary = JSON.parse(row.delivery_summary_json || '{}');
      } catch (_) {}
      return {
        id: row.id,
        eventKey: row.event_key,
        tideType: row.tide_type,
        eventIso: row.event_iso,
        eventTime12: row.event_time_12,
        leadMinutes: row.lead_minutes,
        minutesRemaining: row.minutes_remaining,
        heightMeters: row.height_meters,
        recessionKm: row.recession_km,
        title: row.title,
        message: row.message,
        recipientsNotified: row.recipients_notified,
        deliverySummary,
        triggeredAt: row.triggered_at,
      };
    });
  }

  function attachSseClient(res) {
    if (sseClients.size >= 200) {
      res.writeHead(503, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ error: 'Tide reminder stream capacity reached' }));
      return;
    }
    res.writeHead(200, {
      'Content-Type': 'text/event-stream; charset=utf-8',
      'Cache-Control': 'no-cache, no-transform',
      Connection: 'keep-alive',
      'Access-Control-Allow-Origin': '*',
    });
    res.write(
      `event: connected\ndata: ${JSON.stringify({
        status: 'listening',
        location: 'Chandipur-on-Sea, Balasore',
        leadMinutes: defaultLeadMinutes,
        timestamp: new Date().toISOString(),
      })}\n\n`
    );
    sseClients.add(res);
    res.on('close', () => {
      sseClients.delete(res);
    });
  }

  function broadcastSseEvent(eventName, payload) {
    const frame = `event: ${eventName}\ndata: ${JSON.stringify(payload)}\n\n`;
    let delivered = 0;
    for (const client of Array.from(sseClients)) {
      try {
        client.write(frame);
        delivered += 1;
      } catch (_) {
        sseClients.delete(client);
      }
    }
    return delivered;
  }

  async function dispatchReminderPush(reminderPayload) {
    const subs = listSubsStmt.all();
    const delivery = { sseClients: 0, sseSubscribers: 0, fcmSent: 0, fcmSkippedNoKey: 0, webhooksSent: 0, failed: 0 };

    delivery.sseClients = broadcastSseEvent('tide-reminder', reminderPayload);

    const fcmKey = typeof fcmServerKey === 'function' ? fcmServerKey() : String(fcmServerKey || '');
    const isHigh = reminderPayload.tideType === 'HIGH_TIDE';

    await Promise.all(
      subs.map(async (sub) => {
        if (isHigh && !sub.notify_high_tide) return;
        if (!isHigh && !sub.notify_low_tide) return;

        if (sub.channel === 'SSE') {
          delivery.sseSubscribers += 1;
          return;
        }

        if (sub.channel === 'FCM') {
          if (!fcmKey) {
            delivery.fcmSkippedNoKey += 1;
            return;
          }
          try {
            const res = await fetchImpl('https://fcm.googleapis.com/fcm/send', {
              method: 'POST',
              headers: {
                'Content-Type': 'application/json',
                Authorization: `key=${fcmKey}`,
              },
              body: JSON.stringify({
                to: sub.device_token,
                priority: 'high',
                notification: {
                  title: reminderPayload.title,
                  body: reminderPayload.message,
                },
                data: {
                  type: 'CHANDIPUR_TIDE_REMINDER',
                  tide_type: reminderPayload.tideType,
                  lead_minutes: String(reminderPayload.minutesRemaining || reminderPayload.leadMinutes || 30),
                  event_iso: reminderPayload.eventIso,
                  event_time: reminderPayload.eventTime12,
                  recession_km: String(reminderPayload.recessionKm),
                  height_meters: String(reminderPayload.heightMeters),
                  location: 'Chandipur-on-Sea, Balasore',
                },
              }),
            });
            if (res && res.ok) delivery.fcmSent += 1;
            else delivery.failed += 1;
          } catch (_) {
            delivery.failed += 1;
          }
          return;
        }

        if (sub.channel === 'WEBHOOK') {
          const recheck = validateSafeWebhookUrl(sub.webhook_url);
          if (!recheck.ok) {
            delivery.failed += 1;
            return;
          }
          try {
            const res = await fetchImpl(recheck.url, {
              method: 'POST',
              redirect: 'manual',
              headers: {
                'Content-Type': 'application/json',
                'User-Agent': 'Baleshwar360-ChandipurTideBot/1.0',
              },
              body: JSON.stringify(reminderPayload),
            });
            if (res && res.ok) delivery.webhooksSent += 1;
            else delivery.failed += 1;
          } catch (_) {
            delivery.failed += 1;
          }
        }
      })
    );

    const recipientsNotified = delivery.sseClients + delivery.fcmSent + delivery.webhooksSent;
    return { recipientsNotified, delivery };
  }

  async function evaluateAndDispatch({
    nowMs = Date.now(),
    forceNotify = false,
    tideType = null,
    tidesOverride = null,
  } = {}) {
    totalChecks += 1;
    const tides = tidesOverride || (typeof tidesFetcher === 'function' ? await tidesFetcher(48, new Date(nowMs)) : null);
    if (!tides) {
      throw new Error('Tides fetcher is not configured');
    }

    const evaluation = evaluateChandipurTideReminders(tides, {
      nowMs,
      defaultLeadMinutes,
    });
    const nowIso = new Date(nowMs).toISOString();
    lastCheckedAt = nowIso;
    lastEvaluation = evaluation;

    let candidates = [...evaluation.dueReminders];
    if (forceNotify) {
      const normalizedType = tideType ? String(tideType).trim().toUpperCase() : null;
      if (normalizedType === 'HIGH_TIDE' && evaluation.nextHighTideReminder) {
        candidates = [evaluation.nextHighTideReminder];
      } else if (normalizedType === 'LOW_TIDE' && evaluation.nextLowTideReminder) {
        candidates = [evaluation.nextLowTideReminder];
      } else {
        // Pick whichever tide (High or Low) arrives soonest
        const both = [evaluation.nextLowTideReminder, evaluation.nextHighTideReminder]
          .filter(Boolean)
          .sort((a, b) => a.eventMs - b.eventMs);
        candidates = both.length > 0 ? [both[0]] : [];
      }
    }

    const dispatched = [];
    const deduplicated = [];

    for (const item of candidates) {
      if (!forceNotify) {
        const existing = findEventHistoryStmt.get(item.eventKey);
        if (existing) {
          deduplicated.push(item.eventKey);
          continue;
        }
      }

      const alertId = `tidepush_${crypto.randomBytes(6).toString('hex')}`;
      const reminderPayload = {
        id: alertId,
        location: 'Chandipur-on-Sea, Balasore',
        tideType: item.tideType,
        eventKey: item.eventKey,
        eventIso: item.eventIso,
        eventTime12: item.eventTime12,
        eventDayLabel: item.eventDayLabel,
        leadMinutes: item.leadMinutes,
        minutesRemaining: forceNotify ? item.leadMinutes : item.minutesRemaining,
        heightMeters: item.heightMeters,
        recessionKm: item.recessionKm,
        title: forceNotify
          ? (item.tideType === 'HIGH_TIDE'
              ? `Chandipur High Tide in ${item.leadMinutes} Min — Return to Shore`
              : `Chandipur Low Tide in ${item.leadMinutes} Min — Safe Walk Window`)
          : item.title,
        message: item.message,
        triggeredAt: nowIso,
      };

      const { recipientsNotified, delivery } = await dispatchReminderPush(reminderPayload);
      insertHistoryStmt.run(
        alertId,
        item.eventKey,
        item.tideType,
        item.eventIso,
        item.eventTime12,
        item.leadMinutes,
        reminderPayload.minutesRemaining,
        item.heightMeters,
        item.recessionKm,
        reminderPayload.title,
        reminderPayload.message,
        recipientsNotified,
        JSON.stringify(delivery),
        nowIso
      );
      dispatched.push({
        ...reminderPayload,
        recipientsNotified,
        delivery,
      });
    }

    return {
      dispatched: dispatched.length > 0,
      dispatchedCount: dispatched.length,
      reminders: dispatched,
      deduplicated,
      schedule: evaluation,
      checkedAt: nowIso,
    };
  }

  function startScheduler(intervalMs = 60 * 1000) {
    stopScheduler();
    const safeMs = Math.max(15_000, Math.min(15 * 60 * 1000, Number(intervalMs) || 60_000));
    schedulerTimer = setInterval(() => {
      evaluateAndDispatch().catch(() => {});
    }, safeMs);
    if (typeof schedulerTimer.unref === 'function') {
      schedulerTimer.unref();
    }
    return true;
  }

  function stopScheduler() {
    if (schedulerTimer) {
      clearInterval(schedulerTimer);
      schedulerTimer = null;
    }
    for (const client of Array.from(sseClients)) {
      try {
        client.end();
      } catch (_) {}
      sseClients.delete(client);
    }
  }

  async function getStatus() {
    const subs = listSubscriptions();
    let schedule = lastEvaluation;
    if (!schedule && typeof tidesFetcher === 'function') {
      try {
        const tides = await tidesFetcher(48, new Date());
        schedule = evaluateChandipurTideReminders(tides, { defaultLeadMinutes });
      } catch (_) {}
    }
    return {
      schedulerRunning: Boolean(schedulerTimer),
      leadMinutes: defaultLeadMinutes,
      fcmConfigured: Boolean(typeof fcmServerKey === 'function' ? fcmServerKey() : fcmServerKey),
      activeSubscribers: subs.length,
      liveSseConnections: sseClients.size,
      totalChecks,
      lastCheckedAt,
      schedule,
      recentReminders: getHistory(10),
    };
  }

  function close() {
    stopScheduler();
    db.close();
  }

  return {
    addSubscription,
    listSubscriptions,
    removeSubscription,
    getHistory,
    attachSseClient,
    broadcastSseEvent,
    evaluateAndDispatch,
    startScheduler,
    stopScheduler,
    getStatus,
    close,
  };
}

module.exports = {
  VALID_TIDE_TYPES,
  DEEP_RECESSION_WALK_THRESHOLD_KM,
  validateTideSubscriptionInput,
  evaluateChandipurTideReminders,
  createTideReminderService,
};
