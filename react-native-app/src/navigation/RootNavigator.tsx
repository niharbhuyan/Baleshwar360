import React from 'react';
import { Platform, StyleSheet } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { CoastalColors, platformCardShadow } from '../theme/theme';
import { GpsCoordinate, NewsArticle, TouristHotspot } from '../types/balasore';
import { BalasoreDashboardScreen } from '../screens/BalasoreDashboardScreen';
import { NewsFeedScreen } from '../screens/NewsFeedScreen';
import { NewsDetailScreen } from '../screens/NewsDetailScreen';
import { WeatherAlertsScreen } from '../screens/WeatherAlertsScreen';
import { HotspotsGalleryScreen } from '../screens/HotspotsGalleryScreen';
import { HotspotDetailScreen } from '../screens/HotspotDetailScreen';

export type DashboardStackParamList = {
  DashboardHome: undefined;
  HotspotDetail: { hotspot: TouristHotspot; userCoordinate?: GpsCoordinate | null };
};

export type NewsStackParamList = {
  NewsFeedHome: undefined;
  NewsDetail: { article: NewsArticle };
};

export type WeatherStackParamList = {
  WeatherAlertsHome: undefined;
};

export type HotspotsStackParamList = {
  HotspotsGalleryHome: undefined;
  HotspotDetail: { hotspot: TouristHotspot; userCoordinate?: GpsCoordinate | null };
};

export type RootTabParamList = {
  DashboardTab: undefined;
  NewsTab: undefined;
  WeatherTab: undefined;
  HotspotsTab: undefined;
};

const DashboardStack = createNativeStackNavigator<DashboardStackParamList>();
const NewsStack = createNativeStackNavigator<NewsStackParamList>();
const WeatherStack = createNativeStackNavigator<WeatherStackParamList>();
const HotspotsStack = createNativeStackNavigator<HotspotsStackParamList>();
const Tab = createBottomTabNavigator<RootTabParamList>();

const sharedHeaderOptions = {
  headerStyle: {
    backgroundColor: CoastalColors.surface,
  },
  headerTitleStyle: {
    fontWeight: '700' as const,
    fontSize: 18,
    color: CoastalColors.textPrimary,
  },
  headerTintColor: CoastalColors.primary,
  headerShadowVisible: Platform.OS === 'android',
};

function DashboardStackNavigator() {
  return (
    <DashboardStack.Navigator screenOptions={sharedHeaderOptions}>
      <DashboardStack.Screen
        name="DashboardHome"
        component={BalasoreDashboardScreen}
        options={{ title: 'Baleshwar 360 Dashboard' }}
      />
      <DashboardStack.Screen
        name="HotspotDetail"
        component={HotspotDetailScreen}
        options={({ route }) => ({ title: route.params.hotspot.name })}
      />
    </DashboardStack.Navigator>
  );
}

function NewsStackNavigator() {
  return (
    <NewsStack.Navigator screenOptions={sharedHeaderOptions}>
      <NewsStack.Screen
        name="NewsFeedHome"
        component={NewsFeedScreen}
        options={{ title: 'Baleshwar 360 News' }}
      />
      <NewsStack.Screen
        name="NewsDetail"
        component={NewsDetailScreen}
        options={{ title: 'Article' }}
      />
    </NewsStack.Navigator>
  );
}

function WeatherStackNavigator() {
  return (
    <WeatherStack.Navigator screenOptions={sharedHeaderOptions}>
      <WeatherStack.Screen
        name="WeatherAlertsHome"
        component={WeatherAlertsScreen}
        options={{ title: 'Weather & Tide Alerts' }}
      />
    </WeatherStack.Navigator>
  );
}

function HotspotsStackNavigator() {
  return (
    <HotspotsStack.Navigator screenOptions={sharedHeaderOptions}>
      <HotspotsStack.Screen
        name="HotspotsGalleryHome"
        component={HotspotsGalleryScreen}
        options={{ title: 'Baleshwar 360 Map & Spots' }}
      />
      <HotspotsStack.Screen
        name="HotspotDetail"
        component={HotspotDetailScreen}
        options={({ route }) => ({ title: route.params.hotspot.name })}
      />
    </HotspotsStack.Navigator>
  );
}

interface RootNavigatorProps {
  activeAlertCount?: number;
}

export function RootNavigator({ activeAlertCount = 2 }: RootNavigatorProps) {
  const insets = useSafeAreaInsets();
  const bottomInset = Math.max(insets.bottom, Platform.OS === 'ios' ? 12 : 8);

  return (
    <Tab.Navigator
      initialRouteName="DashboardTab"
      screenOptions={({ route }) => ({
        headerShown: false,
        tabBarActiveTintColor: CoastalColors.primary,
        tabBarInactiveTintColor: CoastalColors.textMuted,
        tabBarHideOnKeyboard: true,
        tabBarStyle: [
          styles.tabBar,
          platformCardShadow(6),
          {
            height: 58 + bottomInset,
            paddingBottom: bottomInset,
            paddingTop: 8,
          },
        ],
        tabBarLabelStyle: styles.tabBarLabel,
        tabBarIcon: ({ focused, color, size }) => {
          let iconName: keyof typeof Ionicons.glyphMap = 'grid-outline';
          if (route.name === 'DashboardTab') {
            iconName = focused ? 'grid' : 'grid-outline';
          } else if (route.name === 'NewsTab') {
            iconName = focused ? 'newspaper' : 'newspaper-outline';
          } else if (route.name === 'WeatherTab') {
            iconName = focused ? 'thunderstorm' : 'thunderstorm-outline';
          } else if (route.name === 'HotspotsTab') {
            iconName = focused ? 'compass' : 'compass-outline';
          }
          return <Ionicons name={iconName} size={size} color={color} />;
        },
      })}
    >
      <Tab.Screen
        name="DashboardTab"
        component={DashboardStackNavigator}
        options={{
          title: 'Dashboard',
          tabBarAccessibilityLabel: 'Baleshwar 360 Weather and Tourism Dashboard Tab',
        }}
      />
      <Tab.Screen
        name="NewsTab"
        component={NewsStackNavigator}
        options={{
          title: 'News',
          tabBarAccessibilityLabel: 'Baleshwar 360 Local News Tab',
        }}
      />
      <Tab.Screen
        name="WeatherTab"
        component={WeatherStackNavigator}
        options={{
          title: 'Alerts',
          tabBarBadge: activeAlertCount > 0 ? activeAlertCount : undefined,
          tabBarBadgeStyle: styles.alertBadge,
          tabBarAccessibilityLabel: 'Baleshwar 360 Real-Time Weather Alerts Tab',
        }}
      />
      <Tab.Screen
        name="HotspotsTab"
        component={HotspotsStackNavigator}
        options={{
          title: 'Explore Map',
          tabBarAccessibilityLabel: 'Baleshwar 360 Interactive Map & Tourism Spots Tab',
        }}
      />
    </Tab.Navigator>
  );
}

const styles = StyleSheet.create({
  tabBar: {
    backgroundColor: CoastalColors.surface,
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: CoastalColors.border,
  },
  tabBarLabel: {
    fontSize: 11,
    fontWeight: '700',
    marginTop: 2,
  },
  alertBadge: {
    backgroundColor: CoastalColors.danger,
    color: CoastalColors.white,
    fontSize: 10,
    fontWeight: '800',
  },
});
