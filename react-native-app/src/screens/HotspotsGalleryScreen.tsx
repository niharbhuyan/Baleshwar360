import React, { useCallback, useEffect, useState } from 'react';
import { NativeStackScreenProps } from '@react-navigation/native-stack';
import { BalasoreTourismHotspotsMapList } from '../components/BalasoreTourismHotspotsMapList';
import { HotspotsStackParamList } from '../navigation/RootNavigator';
import { FALLBACK_HOTSPOTS, fetchBalasoreHotspots } from '../services/balasoreApi';
import { TouristHotspot } from '../types/balasore';

type Props = NativeStackScreenProps<HotspotsStackParamList, 'HotspotsGalleryHome'>;

export function HotspotsGalleryScreen({ navigation }: Props) {
  const [hotspots, setHotspots] = useState<TouristHotspot[]>(FALLBACK_HOTSPOTS);
  const [refreshing, setRefreshing] = useState(false);

  const loadHotspots = useCallback(async () => {
    setRefreshing(true);
    try {
      const { hotspots: list } = await fetchBalasoreHotspots();
      setHotspots(list);
    } finally {
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    loadHotspots();
  }, [loadHotspots]);

  return (
    <BalasoreTourismHotspotsMapList
      hotspots={hotspots}
      refreshing={refreshing}
      onRefresh={loadHotspots}
      onSelectHotspot={(hotspot) => navigation.navigate('HotspotDetail', { hotspot })}
      initialDisplayMode="split"
    />
  );
}
