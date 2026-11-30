import React, { useCallback, useEffect, useState } from 'react';
import {
  Platform,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import {
  FALLBACK_WEATHER,
  fetchBalasoreWeatherSnapshot,
} from '../services/balasoreApi';
import {
  cancelAllScheduledTideNotifications,
  cancelLocalTideNotification,
  getScheduledTideNotificationMap,
  registerForBalasorePushAlerts,
  scheduleAllUpcomingTideNotifications,
  scheduleLocalTideNotification,
  sendLocalBalasoreAlertNotification,
} from '../services/notificationService';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';
import { AlertSeverity, BalasoreWeatherSnapshot, UpcomingTideEvent } from '../types/balasore';

const LEAD_TIME_OPTIONS = [15, 30, 60] as const;

function formatTriggerTime(peakMs: number, leadMinutes: number): string {
  const d = new Date(Math.max(Date.now() + 15_000, peakMs - leadMinutes * 60_000));
  let hours = d.getHours();
  const minutes = String(d.getMinutes()).padStart(2, '0');
  const ampm = hours >= 12 ? 'PM' : 'AM';
  hours = hours % 12 || 12;
  return `${String(hours).padStart(2, '0')}:${minutes} ${ampm}`;
}

function severityStyle(severity: AlertSeverity) {
  switch (severity) {
    case 'CRITICAL':
      return {
        bg: CoastalColors.dangerSoft,
        border: CoastalColors.danger,
        text: CoastalColors.danger,
        icon: 'warning' as const,
      };
    case 'WARNING':
      return {
        bg: CoastalColors.amberSoft,
        border: CoastalColors.amber,
        text: CoastalColors.amber,
        icon: 'thunderstorm' as const,
      };
    default:
      return {
        bg: CoastalColors.primarySoft,
        border: CoastalColors.primary,
        text: CoastalColors.primaryDeep,
        icon: 'water' as const,
      };
  }
}

export function WeatherAlertsScreen() {
  const [weather, setWeather] = useState<BalasoreWeatherSnapshot>(FALLBACK_WEATHER);
  const [refreshing, setRefreshing] = useState(false);
  const [severePushEnabled, setSeverePushEnabled] = useState(false);
  const [tidePushEnabled, setTidePushEnabled] = useState(true);
  const [pushStatus, setPushStatus] = useState<string>(
    'Tap a switch below to register this device for Baleshwar severe weather & Chandipur tide push alerts.'
  );
  const [leadMinutes, setLeadMinutes] = useState<number>(30);
  const [scheduledTideMap, setScheduledTideMap] = useState<Record<string, string>>({});
  const [tideScheduleMessage, setTideScheduleMessage] = useState<string>(
    'Select any upcoming Chandipur High or Low Tide below to schedule a local push notification.'
  );

  const loadWeather = useCallback(async () => {
    setRefreshing(true);
    const [{ weather: snapshot }, existingMap] = await Promise.all([
      fetchBalasoreWeatherSnapshot(),
      getScheduledTideNotificationMap().catch(() => ({})),
    ]);
    setWeather(snapshot);
    setScheduledTideMap(existingMap);
    setRefreshing(false);
  }, []);

  useEffect(() => {
    loadWeather();
  }, [loadWeather]);

  const handleTogglePush = async (nextSevere: boolean, nextTide: boolean) => {
    setSeverePushEnabled(nextSevere);
    setTidePushEnabled(nextTide);

    if (!nextSevere && !nextTide) {
      await cancelAllScheduledTideNotifications().catch(() => undefined);
      setScheduledTideMap({});
      setPushStatus('Push alerts paused on this device.');
      return;
    }

    const result = await registerForBalasorePushAlerts({
      includeWeatherAlerts: nextSevere,
      includeTideAlerts: nextTide,
    });
    setPushStatus(result.statusMessage);
    if (!result.granted) {
      setSeverePushEnabled(false);
      setTidePushEnabled(false);
    }
  };

  const handleToggleSingleTide = async (event: UpcomingTideEvent) => {
    const existingId = scheduledTideMap[event.id];
    if (existingId) {
      await cancelLocalTideNotification(existingId);
      setScheduledTideMap((prev) => {
        const next = { ...prev };
        delete next[event.id];
        return next;
      });
      setTideScheduleMessage(`Cancelled local reminder for ${event.label} (${event.time12}).`);
      return;
    }

    const reg = await registerForBalasorePushAlerts({
      includeWeatherAlerts: severePushEnabled,
      includeTideAlerts: true,
    });
    if (!reg.granted) {
      setTideScheduleMessage(reg.statusMessage);
      return;
    }
    setTidePushEnabled(true);
    const notifId = await scheduleLocalTideNotification(event, leadMinutes);
    setScheduledTideMap((prev) => ({ ...prev, [event.id]: notifId }));
    const triggerAt = formatTriggerTime(event.timestampMs, leadMinutes);
    setTideScheduleMessage(
      `Scheduled ${event.label} alert at ${triggerAt} (${leadMinutes}m before ${event.time12}).`
    );
  };

  const handleScheduleAllTides = async () => {
    const reg = await registerForBalasorePushAlerts({
      includeWeatherAlerts: severePushEnabled,
      includeTideAlerts: true,
    });
    if (!reg.granted) {
      setTideScheduleMessage(reg.statusMessage);
      return;
    }
    setTidePushEnabled(true);
    const map = await scheduleAllUpcomingTideNotifications(weather.upcomingTides, leadMinutes);
    setScheduledTideMap(map);
    setTideScheduleMessage(
      `Scheduled ${Object.keys(map).length} upcoming Chandipur High & Low Tide alerts (${leadMinutes}m prior).`
    );
  };

  const handleClearAllTides = async () => {
    await cancelAllScheduledTideNotifications();
    setScheduledTideMap({});
    setTideScheduleMessage('Cleared all scheduled Chandipur tide notifications.');
  };

  const handleLeadTimeChange = async (mins: number) => {
    setLeadMinutes(mins);
    const activeEventIds = Object.keys(scheduledTideMap);
    if (activeEventIds.length > 0) {
      const activeEvents = weather.upcomingTides.filter((ev) => activeEventIds.includes(ev.id));
      const nextMap = await scheduleAllUpcomingTideNotifications(activeEvents, mins);
      setScheduledTideMap(nextMap);
      setTideScheduleMessage(`Updated ${activeEvents.length} scheduled tide alerts to ${mins}m before peak.`);
    }
  };

  const handleTestSeverePush = async () => {
    const reg = await registerForBalasorePushAlerts({
      includeWeatherAlerts: true,
      includeTideAlerts: tidePushEnabled,
    });
    if (!reg.granted) {
      setPushStatus(reg.statusMessage);
      return;
    }
    setSeverePushEnabled(true);
    await sendLocalBalasoreAlertNotification({
      title: '⚠️ Baleshwar 360 Severe Weather Alert',
      body: `Gusty coastal squall (${weather.windSpeedKmh} km/h ${weather.windDirection}) & heavy showers detected near Chandipur. Stay safe indoors.`,
      channel: 'weather',
    });
    setPushStatus('Test severe weather push notification dispatched!');
  };

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={
        <RefreshControl
          refreshing={refreshing}
          onRefresh={loadWeather}
          tintColor={CoastalColors.primary}
          colors={[CoastalColors.primary]}
        />
      }
    >
      {/* Hero Coastal Weather Telemetry Banner */}
      <View style={[styles.heroCard, platformCardShadow(4)]}>
        <View style={styles.heroTopRow}>
          <View>
            <Text style={styles.heroEyebrow}>BALESHWAR COASTAL WEATHER</Text>
            <Text style={styles.heroLocation}>{weather.location}</Text>
          </View>
          <Ionicons name="partly-sunny" size={34} color="#FCD34D" />
        </View>

        <View style={styles.tempRow}>
          <Text style={styles.tempValue}>{weather.temperatureC}°C</Text>
          <View style={styles.tempMeta}>
            <Text style={styles.conditionText}>{weather.condition}</Text>
            <Text style={styles.feelsText}>Feels like {weather.feelsLikeC}°C</Text>
          </View>
        </View>

        <View style={styles.metricsGrid}>
          <View style={styles.metricPill}>
            <Text style={styles.metricLabel}>HUMIDITY</Text>
            <Text style={styles.metricValue}>{weather.humidityPercent}%</Text>
          </View>
          <View style={styles.metricPill}>
            <Text style={styles.metricLabel}>WIND</Text>
            <Text style={styles.metricValue}>
              {weather.windSpeedKmh} km/h {weather.windDirection}
            </Text>
          </View>
          <View style={styles.metricPill}>
            <Text style={styles.metricLabel}>RAIN (1H)</Text>
            <Text style={styles.metricValue}>{weather.rainfall1hMm.toFixed(1)} mm</Text>
          </View>
        </View>
      </View>

      {/* Push Notification Controls Card */}
      <View style={[styles.card, platformCardShadow(3)]}>
        <View style={styles.sectionHeader}>
          <Ionicons name="notifications-outline" size={20} color={CoastalColors.primary} />
          <Text style={styles.sectionTitle}>Push Notification Support</Text>
        </View>

        <View style={styles.switchRow}>
          <View style={styles.switchTextCol}>
            <Text style={styles.switchTitle}>Hourly Severe Weather Alerts</Text>
            <Text style={styles.switchSub}>
              Cyclone, thunderstorm & heavy rain alerts for Baleshwar
            </Text>
          </View>
          <Switch
            value={severePushEnabled}
            onValueChange={(v) => handleTogglePush(v, tidePushEnabled)}
            trackColor={{ false: CoastalColors.border, true: CoastalColors.primary }}
            thumbColor={Platform.OS === 'android' ? CoastalColors.white : undefined}
          />
        </View>

        <View style={styles.divider} />

        <View style={styles.switchRow}>
          <View style={styles.switchTextCol}>
            <Text style={styles.switchTitle}>Chandipur 30-Min Tide Reminders</Text>
            <Text style={styles.switchSub}>
              Low Tide ({weather.nextLowTideAlertTime}) & High Tide ({weather.nextHighTideAlertTime})
            </Text>
          </View>
          <Switch
            value={tidePushEnabled}
            onValueChange={(v) => handleTogglePush(severePushEnabled, v)}
            trackColor={{ false: CoastalColors.border, true: CoastalColors.emerald }}
            thumbColor={Platform.OS === 'android' ? CoastalColors.white : undefined}
          />
        </View>

        <Text style={styles.pushStatusText}>{pushStatus}</Text>

        <Pressable
          onPress={handleTestSeverePush}
          android_ripple={{ color: 'rgba(255,255,255,0.25)' }}
          style={({ pressed }) => [styles.testPushBtn, pressed && { opacity: 0.88 }]}
        >
          <Ionicons name="notifications" size={18} color={CoastalColors.white} />
          <Text style={styles.testPushText}>Send Test Weather Push Alert</Text>
        </Pressable>
      </View>

      {/* Chandipur Tidal Telemetry Push Notification Scheduler */}
      <View style={[styles.card, platformCardShadow(3)]}>
        <View style={styles.tideCardHeader}>
          <View style={styles.sectionHeader}>
            <Ionicons name="alarm-outline" size={20} color={CoastalColors.primary} />
            <Text style={styles.sectionTitle}>Chandipur Tide Push Scheduler</Text>
          </View>
          <View style={styles.countBadge}>
            <Text style={styles.countBadgeText}>
              {Object.keys(scheduledTideMap).length} set
            </Text>
          </View>
        </View>

        <View style={styles.leadRow}>
          {LEAD_TIME_OPTIONS.map((mins) => {
            const active = leadMinutes === mins;
            return (
              <Pressable
                key={mins}
                onPress={() => handleLeadTimeChange(mins)}
                style={[styles.leadPill, active && styles.leadPillActive]}
              >
                <Text style={[styles.leadPillText, active && styles.leadPillTextActive]}>
                  {mins}m prior
                </Text>
              </Pressable>
            );
          })}
        </View>

        <View style={styles.bulkBtnRow}>
          <Pressable
            onPress={handleScheduleAllTides}
            android_ripple={{ color: 'rgba(255,255,255,0.25)' }}
            style={({ pressed }) => [styles.scheduleAllBtn, pressed && { opacity: 0.88 }]}
          >
            <Ionicons name="notifications-outline" size={16} color={CoastalColors.white} />
            <Text style={styles.scheduleAllBtnText}>Schedule All Upcoming</Text>
          </Pressable>
          <Pressable
            onPress={handleClearAllTides}
            style={({ pressed }) => [styles.clearAllBtn, pressed && { opacity: 0.75 }]}
          >
            <Text style={styles.clearAllBtnText}>Clear</Text>
          </Pressable>
        </View>

        {weather.upcomingTides.map((event) => {
          const isSet = Boolean(scheduledTideMap[event.id]);
          const isHigh = event.type === 'HIGH';
          const accent = isHigh ? CoastalColors.amber : CoastalColors.emerald;
          const triggerAt = formatTriggerTime(event.timestampMs, leadMinutes);

          return (
            <View
              key={event.id}
              style={[
                styles.tideEventRow,
                isSet && { borderColor: accent, backgroundColor: isHigh ? CoastalColors.amberSoft : '#ECFDF5' },
              ]}
            >
              <View style={[styles.tideIconBox, { backgroundColor: isHigh ? CoastalColors.amberSoft : CoastalColors.primarySoft }]}>
                <Ionicons
                  name={isHigh ? 'arrow-up' : 'arrow-down'}
                  size={18}
                  color={accent}
                />
              </View>
              <View style={styles.tideEventMeta}>
                <Text style={styles.tideEventTitle}>
                  {event.label} • {event.dayLabel} {event.time12}
                </Text>
                <Text style={styles.tideEventSub}>
                  {isHigh
                    ? `Peak ${event.heightMeters.toFixed(2)}m • Alert ${triggerAt}`
                    : `Recedes ~${event.recessionKm.toFixed(1)} km • Alert ${triggerAt}`}
                </Text>
              </View>
              <Pressable
                onPress={() => handleToggleSingleTide(event)}
                style={[
                  styles.tideActionBtn,
                  isSet ? { backgroundColor: accent, borderColor: accent } : { borderColor: accent },
                ]}
              >
                <Text style={[styles.tideActionText, { color: isSet ? CoastalColors.white : accent }]}>
                  {isSet ? 'Set' : 'Notify'}
                </Text>
              </Pressable>
            </View>
          );
        })}

        <Text style={styles.pushStatusText}>{tideScheduleMessage}</Text>
      </View>

      {/* Active Alerts List */}
      <Text style={styles.listHeading}>Active Baleshwar Advisories</Text>
      {weather.alerts.map((alert) => {
        const theme = severityStyle(alert.severity);
        return (
          <View
            key={alert.id}
            style={[
              styles.alertCard,
              platformCardShadow(2),
              { backgroundColor: theme.bg, borderLeftColor: theme.border },
            ]}
          >
            <View style={styles.alertHeaderRow}>
              <Ionicons name={theme.icon} size={18} color={theme.text} />
              <Text style={[styles.alertSeverity, { color: theme.text }]}>{alert.severity}</Text>
              <Text style={styles.alertTime}>{alert.issuedAt}</Text>
            </View>
            <Text style={styles.alertTitle}>{alert.title}</Text>
            <Text style={styles.alertMessage}>{alert.message}</Text>
            <Text style={styles.alertAction}>Action: {alert.recommendedAction}</Text>
          </View>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: CoastalColors.background,
  },
  content: {
    padding: Spacing.lg,
    paddingBottom: Spacing.xxl,
    gap: Spacing.lg,
  },
  heroCard: {
    backgroundColor: CoastalColors.primaryDeep,
    borderRadius: Radii.lg,
    padding: Spacing.xl,
    gap: Spacing.lg,
  },
  heroTopRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-start',
  },
  heroEyebrow: {
    fontSize: 10.5,
    fontWeight: '800',
    letterSpacing: 1,
    color: '#7DD3FC',
  },
  heroLocation: {
    fontSize: 14,
    fontWeight: '600',
    color: CoastalColors.white,
    marginTop: 2,
  },
  tempRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.lg,
  },
  tempValue: {
    fontSize: 44,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  tempMeta: {
    flex: 1,
    gap: 2,
  },
  conditionText: {
    fontSize: 15.5,
    fontWeight: '700',
    color: CoastalColors.white,
  },
  feelsText: {
    fontSize: 13,
    color: 'rgba(255,255,255,0.82)',
  },
  metricsGrid: {
    flexDirection: 'row',
    gap: Spacing.sm,
  },
  metricPill: {
    flex: 1,
    backgroundColor: 'rgba(255,255,255,0.12)',
    borderRadius: Radii.sm,
    padding: Spacing.md,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.18)',
  },
  metricLabel: {
    fontSize: 10,
    fontWeight: '700',
    color: '#BAE6FD',
    letterSpacing: 0.5,
  },
  metricValue: {
    fontSize: 13.5,
    fontWeight: '800',
    color: CoastalColors.white,
    marginTop: 3,
  },
  card: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.lg,
    gap: Spacing.md,
  },
  sectionHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  sectionTitle: {
    fontSize: 16.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  switchRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: Spacing.md,
  },
  switchTextCol: {
    flex: 1,
    gap: 2,
  },
  switchTitle: {
    fontSize: 14.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  switchSub: {
    fontSize: 12.5,
    color: CoastalColors.textSecondary,
  },
  divider: {
    height: StyleSheet.hairlineWidth,
    backgroundColor: CoastalColors.border,
  },
  pushStatusText: {
    fontSize: 12.5,
    color: CoastalColors.textSecondary,
    backgroundColor: CoastalColors.surfaceSubtle,
    padding: Spacing.md,
    borderRadius: Radii.sm,
  },
  testPushBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: CoastalColors.primary,
    borderRadius: Radii.md,
    minHeight: 48,
  },
  testPushText: {
    color: CoastalColors.white,
    fontWeight: '700',
    fontSize: 14.5,
  },
  listHeading: {
    fontSize: 16,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  alertCard: {
    borderRadius: Radii.md,
    borderLeftWidth: 4,
    padding: Spacing.lg,
    gap: 6,
  },
  alertHeaderRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  alertSeverity: {
    fontSize: 11.5,
    fontWeight: '800',
    letterSpacing: 0.6,
  },
  alertTime: {
    marginLeft: 'auto',
    fontSize: 11.5,
    color: CoastalColors.textMuted,
  },
  alertTitle: {
    fontSize: 15.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  alertMessage: {
    fontSize: 13.5,
    lineHeight: 19.5,
    color: CoastalColors.textSecondary,
  },
  alertAction: {
    fontSize: 12.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
    marginTop: 2,
  },
  tideCardHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: Spacing.sm,
  },
  countBadge: {
    backgroundColor: CoastalColors.primarySoft,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 999,
  },
  countBadgeText: {
    fontSize: 11.5,
    fontWeight: '800',
    color: CoastalColors.primaryDeep,
  },
  leadRow: {
    flexDirection: 'row',
    gap: Spacing.sm,
  },
  leadPill: {
    flex: 1,
    minHeight: 38,
    borderRadius: Radii.sm,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    backgroundColor: CoastalColors.surfaceSubtle,
    alignItems: 'center',
    justifyContent: 'center',
  },
  leadPillActive: {
    borderColor: CoastalColors.primary,
    backgroundColor: CoastalColors.primarySoft,
  },
  leadPillText: {
    fontSize: 12.5,
    fontWeight: '600',
    color: CoastalColors.textSecondary,
  },
  leadPillTextActive: {
    color: CoastalColors.primaryDeep,
    fontWeight: '800',
  },
  bulkBtnRow: {
    flexDirection: 'row',
    gap: Spacing.sm,
  },
  scheduleAllBtn: {
    flex: 1,
    minHeight: 44,
    borderRadius: Radii.md,
    backgroundColor: CoastalColors.primaryDeep,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
  },
  scheduleAllBtnText: {
    color: CoastalColors.white,
    fontSize: 13,
    fontWeight: '700',
  },
  clearAllBtn: {
    minHeight: 44,
    paddingHorizontal: Spacing.lg,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  clearAllBtnText: {
    fontSize: 13,
    fontWeight: '700',
    color: CoastalColors.textSecondary,
  },
  tideEventRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.sm,
    padding: Spacing.md,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  tideIconBox: {
    width: 34,
    height: 34,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  tideEventMeta: {
    flex: 1,
    gap: 2,
  },
  tideEventTitle: {
    fontSize: 13.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  tideEventSub: {
    fontSize: 12,
    color: CoastalColors.textSecondary,
  },
  tideActionBtn: {
    minHeight: 36,
    minWidth: 64,
    paddingHorizontal: 10,
    borderRadius: Radii.sm,
    borderWidth: 1.2,
    alignItems: 'center',
    justifyContent: 'center',
  },
  tideActionText: {
    fontSize: 12,
    fontWeight: '800',
  },
});
