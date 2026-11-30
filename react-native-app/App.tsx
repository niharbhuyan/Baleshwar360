import React, { useEffect, useRef } from 'react';
import {
  createNavigationContainerRef,
  DefaultTheme,
  NavigationContainer,
} from '@react-navigation/native';
import * as Notifications from 'expo-notifications';
import { StatusBar } from 'expo-status-bar';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { RootNavigator, RootTabParamList } from './src/navigation/RootNavigator';
import { configureNotificationBehavior } from './src/services/notificationService';
import { CoastalColors } from './src/theme/theme';

configureNotificationBehavior();

const navigationRef = createNavigationContainerRef<RootTabParamList>();

const BalasoreNavTheme = {
  ...DefaultTheme,
  colors: {
    ...DefaultTheme.colors,
    primary: CoastalColors.primary,
    background: CoastalColors.background,
    card: CoastalColors.surface,
    text: CoastalColors.textPrimary,
    border: CoastalColors.border,
    notification: CoastalColors.danger,
  },
};

export default function App() {
  const responseListener = useRef<Notifications.EventSubscription | null>(null);

  useEffect(() => {
    responseListener.current = Notifications.addNotificationResponseReceivedListener((response) => {
      const channel = response.notification.request.content.data?.channel;
      if (navigationRef.isReady() && (channel === 'weather' || channel === 'tide')) {
        navigationRef.navigate('WeatherTab');
      }
    });
    return () => {
      responseListener.current?.remove();
    };
  }, []);

  return (
    <SafeAreaProvider>
      <StatusBar style="dark" backgroundColor={CoastalColors.surface} />
      <NavigationContainer ref={navigationRef} theme={BalasoreNavTheme}>
        <RootNavigator activeAlertCount={2} />
      </NavigationContainer>
    </SafeAreaProvider>
  );
}
