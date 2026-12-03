const baseAppJson = require('./app.json');

/**
 * Dynamic Expo config injecting scoped Google Maps API keys from environment variables
 * without hardcoding keys in source control.
 */
module.exports = ({ config }) => {
  const googleMapsApiKey =
    (process.env.GOOGLE_MAPS_API_KEY || process.env.MAPS_API_KEY || '').trim();
  const apiBaseUrl =
    (process.env.EXPO_PUBLIC_API_BASE_URL || baseAppJson.expo.extra.apiBaseUrl).trim();

  return {
    ...config,
    ...baseAppJson.expo,
    ios: {
      ...baseAppJson.expo.ios,
      config: {
        ...(baseAppJson.expo.ios?.config || {}),
        ...(googleMapsApiKey ? { googleMapsApiKey } : {}),
      },
    },
    android: {
      ...baseAppJson.expo.android,
      config: {
        ...(baseAppJson.expo.android?.config || {}),
        googleMaps: {
          apiKey: googleMapsApiKey,
        },
      },
    },
    extra: {
      ...baseAppJson.expo.extra,
      apiBaseUrl,
      googleMapsConfigured: Boolean(googleMapsApiKey),
    },
  };
};
