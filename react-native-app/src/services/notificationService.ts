import Constants from 'expo-constants';
import * as Device from 'expo-device';
import * as Notifications from 'expo-notifications';
import { Platform } from 'react-native';
import { UpcomingTideEvent } from '../types/balasore';
import { registerPushSubscriptionOnBackend } from './balasoreApi';

export const WEATHER_ALERT_CHANNEL_ID = 'balasore-severe-weather';
export const TIDE_REMINDER_CHANNEL_ID = 'chandipur-tide-reminders';

/**
 * Configure foreground notification presentation for both iOS and Android.
 */
export function configureNotificationBehavior(): void {
  Notifications.setNotificationHandler({
    handleNotification: async () => ({
      shouldShowAlert: true,
      shouldPlaySound: true,
      shouldSetBadge: true,
      shouldShowBanner: true,
      shouldShowList: true,
    }),
  });
}

export interface PushRegistrationResult {
  granted: boolean;
  token: string | null;
  syncedWithBackend: boolean;
  statusMessage: string;
}

/**
 * Sets up Android Notification Channels, requests iOS/Android runtime permissions,
 * retrieves an Expo/FCM push token on physical devices, and registers with the Balasore backend.
 */
export async function registerForBalasorePushAlerts(options: {
  includeWeatherAlerts: boolean;
  includeTideAlerts: boolean;
}): Promise<PushRegistrationResult> {
  if (Platform.OS === 'android') {
    await Notifications.setNotificationChannelAsync(WEATHER_ALERT_CHANNEL_ID, {
      name: 'Baleshwar 360 Severe Weather Alerts',
      importance: Notifications.AndroidImportance.MAX,
      vibrationPattern: [0, 350, 200, 350],
      lightColor: '#C62828',
      sound: 'default',
    });

    await Notifications.setNotificationChannelAsync(TIDE_REMINDER_CHANNEL_ID, {
      name: 'Chandipur 30-Min Tide Reminders',
      importance: Notifications.AndroidImportance.HIGH,
      vibrationPattern: [0, 250, 150, 250],
      lightColor: '#006B8F',
      sound: 'default',
    });
  }

  const { status: existingStatus } = await Notifications.getPermissionsAsync();
  let finalStatus = existingStatus;
  if (existingStatus !== 'granted') {
    const requested = await Notifications.requestPermissionsAsync();
    finalStatus = requested.status;
  }

  if (finalStatus !== 'granted') {
    return {
      granted: false,
      token: null,
      syncedWithBackend: false,
      statusMessage: 'Notification permission denied. Enable alerts in device Settings.',
    };
  }

  let token: string | null = null;
  if (Device.isDevice) {
    try {
      const projectId =
        Constants.expoConfig?.extra?.eas?.projectId ?? Constants.easConfig?.projectId;
      const pushToken = await Notifications.getExpoPushTokenAsync(
        projectId ? { projectId } : undefined
      );
      token = pushToken.data;
    } catch {
      token = `local-${Platform.OS}-balasore-device`;
    }
  } else {
    token = `simulator-${Platform.OS}-balasore-preview`;
  }

  const synced =
    token && token.length >= 16
      ? await registerPushSubscriptionOnBackend({
          deviceToken: token,
          includeWeatherAlerts: options.includeWeatherAlerts,
          includeTideAlerts: options.includeTideAlerts,
        })
      : false;

  return {
    granted: true,
    token,
    syncedWithBackend: synced,
    statusMessage: synced
      ? 'Push alerts active & synced with Baleshwar 360 weather server.'
      : 'Local push alerts enabled on this device.',
  };
}

/**
 * Triggers an immediate cross-platform local push notification for severe weather or Chandipur tides.
 */
export async function sendLocalBalasoreAlertNotification(params: {
  title: string;
  body: string;
  channel: 'weather' | 'tide';
}): Promise<void> {
  await Notifications.scheduleNotificationAsync({
    content: {
      title: params.title,
      body: params.body,
      sound: 'default',
      priority: Notifications.AndroidNotificationPriority.MAX,
      data: { region: 'Balasore', channel: params.channel },
    },
    trigger:
      Platform.OS === 'android'
        ? {
            channelId:
              params.channel === 'weather' ? WEATHER_ALERT_CHANNEL_ID : TIDE_REMINDER_CHANNEL_ID,
          }
        : null,
  });
}

/**
 * Schedules a local push notification for a specific upcoming High or Low Tide event
 * at Chandipur Beach, triggered [leadMinutes] prior to the tidal extremum.
 */
export async function scheduleLocalTideNotification(
  event: UpcomingTideEvent,
  leadMinutes = 30
): Promise<string> {
  const clampedLead = Math.max(5, Math.min(120, Math.round(leadMinutes)));
  const triggerMs = Math.max(Date.now() + 15_000, event.timestampMs - clampedLead * 60_000);
  const isHigh = event.type === 'HIGH';

  const title = isHigh
    ? `⚠️ Chandipur High Tide in ${clampedLead}m (${event.time12})`
    : `🌊 Chandipur Low Tide Walk in ${clampedLead}m (${event.time12})`;

  const body = isHigh
    ? `Peak High Tide (~${event.heightMeters.toFixed(2)}m) at ${event.time12}. Return toward the shore promenade before surge.`
    : `Sea receding ~${event.recessionKm.toFixed(1)} km (${event.heightMeters.toFixed(2)}m) — ideal Chandipur seabed walk window.`;

  return Notifications.scheduleNotificationAsync({
    content: {
      title,
      body,
      sound: 'default',
      priority: Notifications.AndroidNotificationPriority.HIGH,
      data: {
        region: 'Balasore',
        channel: 'tide',
        tideEventId: event.id,
        tideType: event.type,
        peakTimestampMs: event.timestampMs,
        leadMinutes: clampedLead,
      },
    },
    trigger: {
      type: Notifications.SchedulableTriggerInputTypes.DATE,
      date: new Date(triggerMs),
      ...(Platform.OS === 'android' ? { channelId: TIDE_REMINDER_CHANNEL_ID } : {}),
    },
  });
}

export async function cancelLocalTideNotification(identifier: string): Promise<void> {
  await Notifications.cancelScheduledNotificationAsync(identifier);
}

/**
 * Queries the OS notification scheduler and returns a map of { [tideEventId]: scheduledNotificationId }.
 */
export async function getScheduledTideNotificationMap(): Promise<Record<string, string>> {
  const scheduled = await Notifications.getAllScheduledNotificationsAsync();
  const map: Record<string, string> = {};
  for (const item of scheduled) {
    const data = item.content.data as Record<string, unknown> | undefined;
    if (data?.channel === 'tide' && typeof data?.tideEventId === 'string') {
      map[data.tideEventId] = item.identifier;
    }
  }
  return map;
}

export async function scheduleAllUpcomingTideNotifications(
  events: UpcomingTideEvent[],
  leadMinutes = 30
): Promise<Record<string, string>> {
  await cancelAllScheduledTideNotifications();
  const map: Record<string, string> = {};
  for (const event of events) {
    if (event.timestampMs > Date.now() + 60_000) {
      map[event.id] = await scheduleLocalTideNotification(event, leadMinutes);
    }
  }
  return map;
}

export async function cancelAllScheduledTideNotifications(): Promise<void> {
  const currentMap = await getScheduledTideNotificationMap();
  await Promise.all(
    Object.values(currentMap).map((id) => Notifications.cancelScheduledNotificationAsync(id))
  );
}
