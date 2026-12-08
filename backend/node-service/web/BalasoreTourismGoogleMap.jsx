import React, { useEffect, useMemo, useRef, useState } from 'react';

/**
 * Balasore District Center Coordinates (Balasore, Odisha, India)
 */
const BALASORE_CENTER = { lat: 21.4942, lng: 86.9336 };

/**
 * Safely validates image URLs so only http/https schemes can be rendered in <img> tags.
 */
function isSafeHttpUrl(url) {
  if (typeof url !== 'string') return false;
  try {
    const parsed = new URL(url.trim());
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch {
    return false;
  }
}

/**
 * Normalizes MongoDB 'Tourism' collection coordinates (GeoJSON [lng, lat] or { lat, lng })
 * into Google Maps LatLngLiteral { lat, lng }.
 */
export function extractLatLngFromTourismDoc(location) {
  if (!location || !location.coordinates) return null;
  if (
    typeof location.coordinates.lat === 'number' &&
    typeof location.coordinates.lng === 'number'
  ) {
    return { lat: location.coordinates.lat, lng: location.coordinates.lng };
  }
  if (
    location.coordinates.type === 'Point' &&
    Array.isArray(location.coordinates.coordinates) &&
    location.coordinates.coordinates.length === 2
  ) {
    const [lng, lat] = location.coordinates.coordinates;
    if (Number.isFinite(lat) && Number.isFinite(lng)) {
      return { lat, lng };
    }
  }
  return null;
}

/**
 * Dynamically loads the Google Maps JavaScript API once per page using a scoped browser key.
 */
function useGoogleMapsScript(googleMapsApiKey) {
  const [status, setStatus] = useState(() =>
    typeof window !== 'undefined' && window.google?.maps ? 'ready' : 'idle'
  );

  useEffect(() => {
    if (typeof window === 'undefined') return undefined;
    if (window.google?.maps) {
      setStatus('ready');
      return undefined;
    }
    if (!googleMapsApiKey || googleMapsApiKey.startsWith('YOUR_')) {
      setStatus('missing-key');
      return undefined;
    }

    const existingScript = document.querySelector('script[data-balasore-gmaps="true"]');
    if (existingScript) {
      const handleLoad = () => setStatus('ready');
      const handleError = () => setStatus('error');
      existingScript.addEventListener('load', handleLoad);
      existingScript.addEventListener('error', handleError);
      return () => {
        existingScript.removeEventListener('load', handleLoad);
        existingScript.removeEventListener('error', handleError);
      };
    }

    setStatus('loading');
    const script = document.createElement('script');
    script.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(
      googleMapsApiKey
    )}&v=weekly`;
    script.async = true;
    script.defer = true;
    script.dataset.balasoreGmaps = 'true';
    script.onload = () => setStatus('ready');
    script.onerror = () => setStatus('error');
    document.head.appendChild(script);

    return undefined;
  }, [googleMapsApiKey]);

  return status;
}

/**
 * BalasoreTourismGoogleMap
 *
 * React component that renders Balasore tourist locations from the MongoDB `Tourism` collection
 * (`locationName`, `coordinates`, `description`, `imageUrls`) as interactive Google Maps markers.
 *
 * Props:
 *  - apiKey?: string       Google Maps JavaScript API key (defaults to env VITE_GOOGLE_MAPS_API_KEY
 *                          or REACT_APP_GOOGLE_MAPS_API_KEY — never hardcoded).
 *  - apiEndpoint?: string  Backend REST endpoint returning MongoDB Tourism locations (default: '/api/tourism').
 *  - locations?: Array     Optional pre-loaded Tourism documents matching the MongoDB schema.
 */
export default function BalasoreTourismGoogleMap({
  apiKey,
  apiEndpoint = '/api/tourism',
  locations: initialLocations = null,
}) {
  const resolvedApiKey =
    apiKey ||
    (typeof import.meta !== 'undefined' && import.meta.env?.VITE_GOOGLE_MAPS_API_KEY) ||
    (typeof process !== 'undefined' && process.env?.REACT_APP_GOOGLE_MAPS_API_KEY) ||
    '';

  const mapsStatus = useGoogleMapsScript(resolvedApiKey);
  const mapContainerRef = useRef(null);
  const mapInstanceRef = useRef(null);
  const markersRef = useRef([]);

  const [locations, setLocations] = useState(() =>
    Array.isArray(initialLocations) ? initialLocations : []
  );
  const [loadingData, setLoadingData] = useState(!Array.isArray(initialLocations));
  const [fetchError, setFetchError] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('ALL');
  const [selectedLocation, setSelectedLocation] = useState(null);
  const [activeImageIndex, setActiveImageIndex] = useState(0);

  // Fetch Balasore Tourism collection documents from Node.js / MongoDB API
  useEffect(() => {
    if (Array.isArray(initialLocations)) {
      setLocations(initialLocations);
      setLoadingData(false);
      return undefined;
    }

    let cancelled = false;
    setLoadingData(true);
    setFetchError('');

    fetch(apiEndpoint)
      .then((res) => {
        if (!res.ok) throw new Error(`Failed to fetch tourism locations (${res.status})`);
        return res.json();
      })
      .then((data) => {
        if (cancelled) return;
        const list = Array.isArray(data?.locations) ? data.locations : [];
        setLocations(list);
        if (list.length > 0) setSelectedLocation(list[0]);
      })
      .catch((err) => {
        if (!cancelled) setFetchError(err.message || 'Unable to load Balasore tourism data');
      })
      .finally(() => {
        if (!cancelled) setLoadingData(false);
      });

    return () => {
      cancelled = true;
    };
  }, [apiEndpoint, initialLocations]);

  const categories = useMemo(() => {
    const unique = new Set(locations.map((loc) => loc.category || 'HERITAGE'));
    return ['ALL', ...Array.from(unique)];
  }, [locations]);

  const visibleLocations = useMemo(() => {
    if (selectedCategory === 'ALL') return locations;
    return locations.filter((loc) => (loc.category || 'HERITAGE') === selectedCategory);
  }, [locations, selectedCategory]);

  // Initialize Google Map & render Markers whenever the Maps SDK and visibleLocations are ready
  useEffect(() => {
    if (mapsStatus !== 'ready' || !mapContainerRef.current || !window.google?.maps) return;

    if (!mapInstanceRef.current) {
      mapInstanceRef.current = new window.google.maps.Map(mapContainerRef.current, {
        center: BALASORE_CENTER,
        zoom: 10,
        mapTypeControl: true,
        streetViewControl: false,
        fullscreenControl: true,
      });
    }

    // Clear previous markers cleanly before re-rendering filtered pins
    markersRef.current.forEach((marker) => marker.setMap(null));
    markersRef.current = [];

    const bounds = new window.google.maps.LatLngBounds();

    visibleLocations.forEach((site) => {
      const position = extractLatLngFromTourismDoc(site);
      if (!position) return;

      bounds.extend(position);

      const marker = new window.google.maps.Marker({
        position,
        map: mapInstanceRef.current,
        title: site.locationName,
        animation:
          selectedLocation && selectedLocation.locationName === site.locationName
            ? window.google.maps.Animation.BOUNCE
            : null,
      });

      marker.addListener('click', () => {
        setSelectedLocation(site);
        setActiveImageIndex(0);
        mapInstanceRef.current.panTo(position);
        mapInstanceRef.current.setZoom(13);
      });

      markersRef.current.push(marker);
    });

    if (visibleLocations.length > 1 && !selectedLocation) {
      mapInstanceRef.current.fitBounds(bounds);
    }
  }, [mapsStatus, visibleLocations, selectedLocation]);

  const handleSelectSiteFromList = (site) => {
    setSelectedLocation(site);
    setActiveImageIndex(0);
    const pos = extractLatLngFromTourismDoc(site);
    if (pos && mapInstanceRef.current) {
      mapInstanceRef.current.panTo(pos);
      mapInstanceRef.current.setZoom(13);
    }
  };

  const selectedCoords = extractLatLngFromTourismDoc(selectedLocation);
  const safeSelectedImages = (selectedLocation?.imageUrls || []).filter(isSafeHttpUrl);
  const activePhotoUrl = safeSelectedImages[activeImageIndex] || safeSelectedImages[0] || '';

  return (
    <section
      aria-label="Balasore Tourism Interactive Google Map"
      style={{
        fontFamily: 'system-ui, -apple-system, sans-serif',
        maxWidth: 1120,
        margin: '0 auto',
        padding: 16,
        color: '#0f172a',
      }}
    >
      <header
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: 12,
          marginBottom: 14,
        }}
      >
        <div>
          <h2 style={{ margin: 0, fontSize: 22, fontWeight: 800 }}>
            Balasore Tourism Explorer Map
          </h2>
          <p style={{ margin: '4px 0 0', fontSize: 13, color: '#475569' }}>
            MongoDB Tourism Collection • {visibleLocations.length} interactive Google Maps markers
          </p>
        </div>

        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
          {categories.map((cat) => {
            const active = selectedCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                style={{
                  padding: '6px 12px',
                  borderRadius: 999,
                  border: active ? '1px solid #0284c7' : '1px solid #cbd5e1',
                  background: active ? '#0284c7' : '#ffffff',
                  color: active ? '#ffffff' : '#334155',
                  fontSize: 12,
                  fontWeight: 600,
                  cursor: 'pointer',
                }}
              >
                {cat.replace('_', ' ')}
              </button>
            );
          })}
        </div>
      </header>

      {fetchError && (
        <div
          role="alert"
          style={{
            padding: 12,
            marginBottom: 12,
            borderRadius: 10,
            background: '#fef2f2',
            border: '1px solid #fecaca',
            color: '#991b1b',
            fontSize: 13,
          }}
        >
          {fetchError}
        </div>
      )}

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'minmax(0, 1.8fr) minmax(280px, 1fr)',
          gap: 16,
          alignItems: 'start',
        }}
      >
        {/* Google Map Canvas Container */}
        <div
          style={{
            position: 'relative',
            borderRadius: 16,
            overflow: 'hidden',
            border: '1px solid #cbd5e1',
            minHeight: 460,
            background: '#e2e8f0',
          }}
        >
          {mapsStatus === 'missing-key' && (
            <div
              style={{
                padding: 24,
                textAlign: 'center',
                color: '#334155',
                fontSize: 14,
              }}
            >
              <strong>Google Maps API Key Required:</strong> Configure{' '}
              <code>VITE_GOOGLE_MAPS_API_KEY</code> (or pass <code>apiKey</code> prop) to render
              live Google Maps tiles.
            </div>
          )}

          {mapsStatus === 'error' && (
            <div style={{ padding: 24, textAlign: 'center', color: '#991b1b', fontSize: 14 }}>
              Unable to load Google Maps JavaScript SDK. Please verify your API key and network.
            </div>
          )}

          <div
            ref={mapContainerRef}
            data-testid="balasore-google-map-canvas"
            style={{ width: '100%', height: 460 }}
          />
        </div>

        {/* Selected Location Detail Card + Marker Directory */}
        <aside style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          {selectedLocation && (
            <article
              style={{
                borderRadius: 16,
                overflow: 'hidden',
                border: '1px solid #cbd5e1',
                background: '#ffffff',
                boxShadow: '0 4px 14px rgba(15, 23, 42, 0.06)',
              }}
            >
              {activePhotoUrl && (
                <div style={{ position: 'relative', height: 180, background: '#0f172a' }}>
                  <img
                    src={activePhotoUrl}
                    alt={selectedLocation.locationName}
                    style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }}
                  />
                  {safeSelectedImages.length > 1 && (
                    <div
                      style={{
                        position: 'absolute',
                        bottom: 8,
                        right: 8,
                        display: 'flex',
                        gap: 6,
                      }}
                    >
                      {safeSelectedImages.map((imgUrl, idx) => (
                        <button
                          key={imgUrl}
                          type="button"
                          onClick={() => setActiveImageIndex(idx)}
                          aria-label={`View photo ${idx + 1}`}
                          style={{
                            width: 10,
                            height: 10,
                            borderRadius: '50%',
                            border: '1px solid #ffffff',
                            background: idx === activeImageIndex ? '#38bdf8' : 'rgba(0,0,0,0.5)',
                            cursor: 'pointer',
                            padding: 0,
                          }}
                        />
                      ))}
                    </div>
                  )}
                </div>
              )}

              <div style={{ padding: 14 }}>
                <div
                  style={{
                    fontSize: 11,
                    fontWeight: 700,
                    color: '#0284c7',
                    textTransform: 'uppercase',
                    letterSpacing: 0.6,
                  }}
                >
                  {selectedLocation.category || 'TOURISM'}
                </div>
                <h3 style={{ margin: '4px 0 6px', fontSize: 17, fontWeight: 800 }}>
                  {selectedLocation.locationName}
                </h3>
                {selectedCoords && (
                  <p style={{ margin: '0 0 8px', fontSize: 12, color: '#64748b' }}>
                    GPS: {selectedCoords.lat.toFixed(4)}° N, {selectedCoords.lng.toFixed(4)}° E
                  </p>
                )}
                <p style={{ margin: '0 0 12px', fontSize: 13, lineHeight: 1.5, color: '#334155' }}>
                  {selectedLocation.description}
                </p>

                {selectedCoords && (
                  <a
                    href={`https://www.google.com/maps/dir/?api=1&destination=${selectedCoords.lat},${selectedCoords.lng}`}
                    target="_blank"
                    rel="noopener noreferrer"
                    style={{
                      display: 'inline-block',
                      padding: '8px 14px',
                      borderRadius: 10,
                      background: '#0284c7',
                      color: '#ffffff',
                      fontSize: 13,
                      fontWeight: 700,
                      textDecoration: 'none',
                    }}
                  >
                    Open in Google Maps
                  </a>
                )}
              </div>
            </article>
          )}

          {/* Clickable List of Tourism Markers */}
          <div
            style={{
              borderRadius: 16,
              border: '1px solid #e2e8f0',
              background: '#f8fafc',
              padding: 10,
              maxHeight: 240,
              overflowY: 'auto',
            }}
          >
            {loadingData ? (
              <p style={{ margin: 8, fontSize: 13, color: '#64748b' }}>
                Loading Balasore tourism markers...
              </p>
            ) : (
              visibleLocations.map((site) => {
                const isSelected = selectedLocation?.locationName === site.locationName;
                return (
                  <button
                    key={site.id || site.locationName}
                    type="button"
                    onClick={() => handleSelectSiteFromList(site)}
                    style={{
                      width: '100%',
                      textAlign: 'left',
                      padding: '8px 10px',
                      marginBottom: 6,
                      borderRadius: 10,
                      border: isSelected ? '1px solid #0284c7' : '1px solid transparent',
                      background: isSelected ? '#e0f2fe' : '#ffffff',
                      cursor: 'pointer',
                    }}
                  >
                    <div style={{ fontSize: 13, fontWeight: 700, color: '#0f172a' }}>
                      {site.locationName}
                    </div>
                    <div style={{ fontSize: 11, color: '#64748b' }}>
                      {site.category || 'HERITAGE'} • {(site.imageUrls || []).length} photos
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </aside>
      </div>
    </section>
  );
}
