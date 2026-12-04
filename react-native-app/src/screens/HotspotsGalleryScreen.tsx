import React, { useCallback, useEffect, useState } from 'react';
import { NativeStackScreenProps } from '@react-navigation/native-stack';
import { BalasoreTourismHotspotsMapList } from '../components/BalasoreTourismHotspotsMapList';
import { HotspotsStackParamList } from '../navigation/RootNavigator';
import {
  enrichHotspotWithHistory,
  FALLBACK_HOTSPOTS,
  fetchBalasoreHotspots,
} from '../services/balasoreApi';
import { requestAndGetCurrentGpsLocation } from '../services/gpsLocationService';
import { GpsCoordinate, TouristHotspot } from '../types/balasore';

type Props = NativeStackScreenProps<HotspotsStackParamList, 'HotspotsGalleryHome'>;

export function HotspotsGalleryScreen({ navigation }: Props) {
  const [hotspots, setHotspots] = useState<TouristHotspot[]>(() =>
    FALLBACK_HOTSPOTS.map(enrichHotspotWithHistory)
  );
  const [userCoord, setUserCoord] = useState<GpsCoordinate | null>(null);
  const [refreshing, setRefreshing] = useState(false);

  const loadHotspots = useCallback(async (coordOverride?: GpsCoordinate | null) => {
    setRefreshing(true);
    try {
      let activeCoord = coordOverride ?? userCoord;
      if (!activeCoord) {
        const gps = await requestAndGetCurrentGpsLocation();
        if (gps.coordinate) {
          activeCoord = gps.coordinate;
          setUserCoord(gps.coordinate);
        }
      }
      const { hotspots: list } = await fetchBalasoreHotspots(activeCoord);
      setHotspots(list);
    } finally {
      setRefreshing(false);
    }
  }, [userCoord]);

  useEffect(() => {
    loadHotspots();
  }, [loadHotspots]);

  return (
    <BalasoreTourismHotspotsMapList
      hotspots={hotspots}
      refreshing={refreshing}
      onRefresh={() => loadHotspots(userCoord)}
      onSelectHotspot={(hotspot) =>
        navigation.navigate('HotspotDetail', { hotspot, userCoordinate: userCoord })
      }
      initialDisplayMode="split"
      userCoordinate={userCoord}
      onUserCoordinateChange={(coord) => setUserCoord(coord)}
    />
  );
}
