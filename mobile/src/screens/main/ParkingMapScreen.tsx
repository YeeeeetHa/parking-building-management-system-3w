import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Linking,
  Modal,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import * as Location from 'expo-location';
import { Ionicons } from '@expo/vector-icons';
import { WebView, type WebViewMessageEvent } from 'react-native-webview';
import { apiRequest } from '../../api/client';
import { ENDPOINTS } from '../../api/endpoints';
import { SpButton } from '../../components/SpButton';
import type { AppStackParamList } from '../../navigation/types';
import { useTheme } from '../../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow, type ColorPalette } from '../../theme/tokens';
import {
  AMENITY_OPTIONS,
  formatShortVndPill,
  formatVnd,
  type FeeCalculationResponse,
  type MapPlotSummary,
  type PlotDetail,
  type VehicleType,
} from '../../types/parkingPlot';

type Props = NativeStackScreenProps<AppStackParamList, 'ParkingMap'>;

const DURATION_PRESETS = [
  { label: '1h', minutes: 60 },
  { label: '2h', minutes: 120 },
  { label: '4h', minutes: 240 },
  { label: '8h', minutes: 480 },
  { label: '12h', minutes: 720 },
  { label: '24h', minutes: 1440 },
] as const;

const DEFAULT_CENTER = { lat: 10.7769, lng: 106.7009 };

function buildLeafletHtml(
  plots: MapPlotSummary[],
  selectedPlotId: number | null,
  userLocation: { lat: number; lng: number } | null,
  isDark: boolean,
  colors: ColorPalette,
): string {
  const markersJson = JSON.stringify(
    plots
      .filter((p) => Number.isFinite(Number(p.latitude)) && Number.isFinite(Number(p.longitude)))
      .map((p) => ({
        plotId: p.plotId,
        name: p.name,
        lat: Number(p.latitude),
        lng: Number(p.longitude),
        pill: formatShortVndPill(p.startingFee, p.startingPricingModel),
        selected: p.plotId === selectedPlotId,
      })),
  );
  const userJson = JSON.stringify(userLocation);
  const center = userLocation
    ? userLocation
    : plots.length > 0 &&
        Number.isFinite(Number(plots[0].latitude)) &&
        Number.isFinite(Number(plots[0].longitude))
      ? { lat: Number(plots[0].latitude), lng: Number(plots[0].longitude) }
      : DEFAULT_CENTER;

  const tileUrl = isDark
    ? 'https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png'
    : 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';

  return `<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
  <style>
    html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: ${colors.canvas}; }
    .sp-pill {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      padding: 4px 10px;
      border-radius: 999px;
      font-family: -apple-system, BlinkMacSystemFont, "Inter", sans-serif;
      font-size: 12px;
      font-weight: 700;
      white-space: nowrap;
      border: 2px solid ${colors.surface};
      background: ${colors.primary};
      color: ${colors.onPrimary};
      box-shadow: 0 4px 12px rgba(7, 33, 20, 0.3);
      transform: translate(-50%, -50%);
    }
    .sp-pill.active {
      background: ${colors.heroBg};
      color: ${colors.primary};
      border-color: ${colors.primary};
      transform: translate(-50%, -50%) scale(1.1);
    }
    .sp-user-dot {
      width: 14px;
      height: 14px;
      border-radius: 50%;
      background: #2563EB;
      border: 3px solid #FFFFFF;
      box-shadow: 0 0 0 6px rgba(37, 99, 235, 0.25);
    }
  </style>
</head>
<body>
  <div id="map"></div>
  <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
  <script>
    const markersData = ${markersJson};
    const userLoc = ${userJson};
    const map = L.map('map', { zoomControl: true }).setView([${center.lat}, ${center.lng}], 13);
    L.tileLayer('${tileUrl}', { maxZoom: 19 }).addTo(map);

    function emitSelect(plotId) {
      const payload = JSON.stringify({ type: 'selectPlot', plotId: plotId });
      if (window.ReactNativeWebView && window.ReactNativeWebView.postMessage) {
        window.ReactNativeWebView.postMessage(payload);
      } else if (window.parent && window.parent !== window) {
        window.parent.postMessage(payload, '*');
      }
    }

    const bounds = [];
    markersData.forEach(function(item) {
      const icon = L.divIcon({
        className: '',
        html: '<div class="sp-pill' + (item.selected ? ' active' : '') + '">' + item.pill + '</div>',
        iconSize: [0, 0]
      });
      const marker = L.marker([item.lat, item.lng], { icon: icon }).addTo(map);
      marker.on('click', function() { emitSelect(item.plotId); });
      bounds.push([item.lat, item.lng]);
    });

    if (userLoc) {
      const userIcon = L.divIcon({ className: '', html: '<div class="sp-user-dot"></div>', iconSize: [14, 14] });
      L.marker([userLoc.lat, userLoc.lng], { icon: userIcon }).addTo(map);
      bounds.push([userLoc.lat, userLoc.lng]);
    }

    if (bounds.length > 1 && !userLoc) {
      map.fitBounds(bounds, { padding: [36, 36], maxZoom: 15 });
    }
  </script>
</body>
</html>`;
}

export function ParkingMapScreen({ navigation }: Props) {
  const { colors, isDark } = useTheme();

  const [vehicleTypes, setVehicleTypes] = useState<VehicleType[]>([]);
  const [plots, setPlots] = useState<MapPlotSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  const [searchText, setSearchText] = useState('');
  const [debouncedQ, setDebouncedQ] = useState('');
  const [selectedVehicleTypeId, setSelectedVehicleTypeId] = useState<number | undefined>(undefined);
  const [open24h, setOpen24h] = useState(false);
  const [viewMode, setViewMode] = useState<'map' | 'list'>('map');
  const [userLocation, setUserLocation] = useState<{ lat: number; lng: number } | null>(null);
  const [locating, setLocating] = useState(false);

  const [selectedPlotId, setSelectedPlotId] = useState<number | null>(null);
  const [detailPlot, setDetailPlot] = useState<PlotDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailVisible, setDetailVisible] = useState(false);

  const [calcVehicleId, setCalcVehicleId] = useState<number>(0);
  const [durationMinutes, setDurationMinutes] = useState<number>(120);
  const [calcResult, setCalcResult] = useState<FeeCalculationResponse | null>(null);
  const [calcLoading, setCalcLoading] = useState(false);
  const [calcError, setCalcError] = useState('');

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedQ(searchText.trim()), 300);
    return () => clearTimeout(timer);
  }, [searchText]);

  useEffect(() => {
    let active = true;
    apiRequest<{ vehicleTypes?: VehicleType[] }>(ENDPOINTS.public.vehicleTypes, {
      skipAuth: true,
    })
      .then((data) => {
        if (active && Array.isArray(data.vehicleTypes)) {
          setVehicleTypes(data.vehicleTypes);
        }
      })
      .catch(() => {
        // Non-fatal filter options
      });
    return () => {
      active = false;
    };
  }, []);

  const loadPlots = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const params: string[] = ['size=100'];
      if (debouncedQ) params.push(`q=${encodeURIComponent(debouncedQ)}`);
      if (selectedVehicleTypeId) params.push(`vehicleTypeId=${selectedVehicleTypeId}`);
      if (open24h) params.push('open24h=true');

      const data = await apiRequest<{ content?: MapPlotSummary[] }>(
        `${ENDPOINTS.public.parkingPlots.list}?${params.join('&')}`,
        { skipAuth: true },
      );
      setPlots(Array.isArray(data.content) ? data.content : []);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to load parking locations.');
      setPlots([]);
    } finally {
      setLoading(false);
    }
  }, [debouncedQ, selectedVehicleTypeId, open24h]);

  useEffect(() => {
    void loadPlots();
  }, [loadPlots]);

  const openPlotDetails = useCallback(async (plotId: number) => {
    setSelectedPlotId(plotId);
    setDetailVisible(true);
    setDetailLoading(true);
    setCalcResult(null);
    setCalcError('');

    try {
      const data = await apiRequest<{ plot?: PlotDetail }>(
        ENDPOINTS.public.parkingPlots.byId(plotId),
        { skipAuth: true },
      );
      if (!data.plot) {
        throw new Error('Parking plot details unavailable.');
      }
      setDetailPlot(data.plot);
      if (data.plot.vehicleFees.length > 0) {
        setCalcVehicleId(data.plot.vehicleFees[0].vehicleTypeId);
      } else {
        setCalcVehicleId(0);
      }
    } catch (err) {
      setDetailPlot(null);
      setCalcError(err instanceof Error ? err.message : 'Unable to load plot details.');
    } finally {
      setDetailLoading(false);
    }
  }, []);

  const handleCalculateFee = async () => {
    if (!detailPlot || !calcVehicleId) return;
    setCalcLoading(true);
    setCalcError('');
    try {
      const data = await apiRequest<FeeCalculationResponse>(
        ENDPOINTS.public.parkingPlots.calculateFee(detailPlot.plotId),
        {
          method: 'POST',
          skipAuth: true,
          body: {
            vehicleTypeId: calcVehicleId,
            durationMinutes,
          },
        },
      );
      setCalcResult(data);
    } catch (err) {
      setCalcError(err instanceof Error ? err.message : 'Could not calculate parking fee.');
    } finally {
      setCalcLoading(false);
    }
  };

  const handleNearMe = async () => {
    setLocating(true);
    try {
      const permission = await Location.requestForegroundPermissionsAsync();
      if (permission.status !== 'granted') {
        setErrorMsg('Location permission denied. Showing default city center.');
        return;
      }
      const pos = await Location.getCurrentPositionAsync({
        accuracy: Location.Accuracy.Balanced,
      });
      setUserLocation({ lat: pos.coords.latitude, lng: pos.coords.longitude });
    } catch {
      setErrorMsg('Unable to read current GPS coordinates.');
    } finally {
      setLocating(false);
    }
  };

  const handleGoToLocation = async (lat: number, lng: number, label: string) => {
    const googleUrl = `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(
      `${lat},${lng}`,
    )}`;
    if (Platform.OS === 'ios') {
      const appleUrl = `maps://?daddr=${lat},${lng}&q=${encodeURIComponent(label)}`;
      const canApple = await Linking.canOpenURL(appleUrl).catch(() => false);
      if (canApple) {
        await Linking.openURL(appleUrl);
        return;
      }
    }
    await Linking.openURL(googleUrl);
  };

  const sortedPlots = useMemo(() => {
    if (!userLocation) return plots;
    const distSq = (lat: number, lng: number) =>
      (lat - userLocation.lat) ** 2 + (lng - userLocation.lng) ** 2;
    return [...plots].sort(
      (a, b) => distSq(Number(a.latitude), Number(a.longitude)) - distSq(Number(b.latitude), Number(b.longitude)),
    );
  }, [plots, userLocation]);

  const mapHtml = useMemo(
    () => buildLeafletHtml(sortedPlots, selectedPlotId, userLocation, isDark, colors),
    [sortedPlots, selectedPlotId, userLocation, isDark, colors],
  );

  const handleMapPayload = useCallback(
    (raw: string) => {
      try {
        const parsed = JSON.parse(raw) as { type?: string; plotId?: number };
        if (parsed.type === 'selectPlot' && typeof parsed.plotId === 'number') {
          void openPlotDetails(parsed.plotId);
        }
      } catch {
        // Ignore malformed bridge messages
      }
    },
    [openPlotDetails],
  );

  const handleWebViewMessage = (event: WebViewMessageEvent) => {
    handleMapPayload(event.nativeEvent.data);
  };

  useEffect(() => {
    if (Platform.OS !== 'web' || typeof window === 'undefined') return;
    const listener = (event: MessageEvent) => {
      if (typeof event.data === 'string') {
        handleMapPayload(event.data);
      }
    };
    window.addEventListener('message', listener);
    return () => window.removeEventListener('message', listener);
  }, [handleMapPayload]);

  const amenityMap = useMemo(() => {
    const map = new Map<string, (typeof AMENITY_OPTIONS)[number]>();
    for (const item of AMENITY_OPTIONS) {
      map.set(item.code, item);
    }
    return map;
  }, []);

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      {/* Top Bar */}
      <View
        style={[
          styles.topBar,
          { backgroundColor: colors.surface, borderBottomColor: colors.line },
        ]}
      >
        <Pressable
          onPress={() => navigation.goBack()}
          hitSlop={10}
          accessibilityRole="button"
          accessibilityLabel="Back"
          style={[styles.iconCircleBtn, { backgroundColor: colors.surfaceSoft }]}
        >
          <Ionicons name="arrow-back" size={20} color={colors.ink} />
        </Pressable>

        <View style={styles.topTitleWrap}>
          <Text style={[styles.topTitle, { color: colors.ink }]}>Parking Map</Text>
          <Text style={[styles.topCount, { color: colors.muted }]}>
            {loading ? 'Loading plots…' : `${sortedPlots.length} published plots`}
          </Text>
        </View>

        <Pressable
          onPress={handleNearMe}
          disabled={locating}
          style={[styles.pillBtn, { backgroundColor: colors.primarySoft }]}
        >
          <Ionicons name="locate-outline" size={16} color={colors.link} />
          <Text style={[styles.pillBtnText, { color: colors.link }]}>
            {locating ? '…' : 'Near Me'}
          </Text>
        </Pressable>

        <Pressable
          onPress={() => setViewMode((m) => (m === 'map' ? 'list' : 'map'))}
          style={[
            styles.pillBtn,
            { backgroundColor: colors.surfaceSoft, borderColor: colors.line, borderWidth: 1 },
          ]}
        >
          <Ionicons
            name={viewMode === 'map' ? 'list-outline' : 'map-outline'}
            size={16}
            color={colors.ink}
          />
          <Text style={[styles.pillBtnText, { color: colors.ink }]}>
            {viewMode === 'map' ? 'List' : 'Map'}
          </Text>
        </Pressable>
      </View>

      {/* Search & Filter Toolbar */}
      <View
        style={[
          styles.filterSection,
          { backgroundColor: colors.surface, borderBottomColor: colors.line },
        ]}
      >
        <View
          style={[
            styles.searchBox,
            { backgroundColor: colors.surfaceSoft, borderColor: colors.line },
          ]}
        >
          <Ionicons name="search-outline" size={17} color={colors.muted} />
          <TextInput
            value={searchText}
            onChangeText={setSearchText}
            placeholder="Search parking name, street, district…"
            placeholderTextColor={colors.muted}
            style={[styles.searchInput, { color: colors.ink }]}
          />
          {searchText ? (
            <Pressable onPress={() => setSearchText('')} hitSlop={8}>
              <Ionicons name="close-circle" size={17} color={colors.muted} />
            </Pressable>
          ) : null}
        </View>

        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.chipsRow}
        >
          <Pressable
            onPress={() => setOpen24h((prev) => !prev)}
            style={[
              styles.chip,
              {
                backgroundColor: open24h ? colors.primary : colors.surfaceSoft,
                borderColor: open24h ? colors.primary : colors.line,
              },
            ]}
          >
            <Text
              style={[
                styles.chipText,
                { color: open24h ? colors.onPrimary : colors.ink },
              ]}
            >
              24/7 Only
            </Text>
          </Pressable>

          <Pressable
            onPress={() => setSelectedVehicleTypeId(undefined)}
            style={[
              styles.chip,
              {
                backgroundColor:
                  selectedVehicleTypeId === undefined ? colors.primarySoft : colors.surfaceSoft,
                borderColor:
                  selectedVehicleTypeId === undefined ? colors.primary : colors.line,
              },
            ]}
          >
            <Text
              style={[
                styles.chipText,
                { color: selectedVehicleTypeId === undefined ? colors.link : colors.ink },
              ]}
            >
              All Vehicles
            </Text>
          </Pressable>

          {vehicleTypes.map((vt) => {
            const active = selectedVehicleTypeId === vt.vehicleTypeId;
            return (
              <Pressable
                key={vt.vehicleTypeId}
                onPress={() =>
                  setSelectedVehicleTypeId(active ? undefined : vt.vehicleTypeId)
                }
                style={[
                  styles.chip,
                  {
                    backgroundColor: active ? colors.primary : colors.surfaceSoft,
                    borderColor: active ? colors.primary : colors.line,
                  },
                ]}
              >
                <Text
                  style={[
                    styles.chipText,
                    { color: active ? colors.onPrimary : colors.ink },
                  ]}
                >
                  {vt.displayName}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>
      </View>

      {errorMsg ? (
        <View
          style={[
            styles.errorBar,
            { backgroundColor: colors.dangerSoft, borderBottomColor: colors.danger },
          ]}
        >
          <Text style={[styles.errorBarText, { color: colors.danger }]}>{errorMsg}</Text>
          <Pressable onPress={() => void loadPlots()}>
            <Text style={[styles.retryText, { color: colors.link }]}>Retry</Text>
          </Pressable>
        </View>
      ) : null}

      {/* Main Map or List Area */}
      {viewMode === 'map' ? (
        <View style={styles.mapContainer}>
          {Platform.OS === 'web' ? (
            React.createElement('iframe', {
              title: 'SmartParking Map',
              srcDoc: mapHtml,
              style: { width: '100%', height: '100%', border: 'none' },
            })
          ) : (
            <WebView<unknown>
              originWhitelist={['*']}
              source={{ html: mapHtml }}
              onMessage={handleWebViewMessage}
              style={styles.webView}
              javaScriptEnabled
              domStorageEnabled
            />
          )}

          {loading ? (
            <View style={[styles.mapLoadingBadge, { backgroundColor: colors.surface }]}>
              <ActivityIndicator size="small" color={colors.primaryDark} />
              <Text style={[styles.mapLoadingText, { color: colors.ink }]}>
                Refreshing map…
              </Text>
            </View>
          ) : null}

          {!loading && sortedPlots.length > 0 ? (
            <View style={styles.bottomStripWrap}>
              <FlatList
                horizontal
                data={sortedPlots}
                keyExtractor={(item) => String(item.plotId)}
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.bottomStripContent}
                renderItem={({ item }) => {
                  const selected = item.plotId === selectedPlotId;
                  return (
                    <Pressable
                      onPress={() => void openPlotDetails(item.plotId)}
                      style={[
                        styles.stripCard,
                        getCardShadow(isDark),
                        {
                          backgroundColor: colors.surface,
                          borderColor: selected ? colors.primary : colors.line,
                        },
                      ]}
                    >
                      <View style={styles.stripTop}>
                        <View
                          style={[
                            styles.pricePill,
                            { backgroundColor: colors.primarySoft },
                          ]}
                        >
                          <Text style={[styles.pricePillText, { color: colors.link }]}>
                            {formatShortVndPill(item.startingFee, item.startingPricingModel)}
                          </Text>
                        </View>
                        <Text style={[styles.hoursLabel, { color: colors.muted }]}>
                          {item.isOpen24h ? '24/7' : item.operatingHours}
                        </Text>
                      </View>
                      <Text style={[styles.stripTitle, { color: colors.ink }]} numberOfLines={1}>
                        {item.name}
                      </Text>
                      <Text style={[styles.stripAddr, { color: colors.muted }]} numberOfLines={1}>
                        {[item.addressLine, item.wardDistrict].filter(Boolean).join(', ')}
                      </Text>
                    </Pressable>
                  );
                }}
              />
            </View>
          ) : null}
        </View>
      ) : (
        <FlatList
          data={sortedPlots}
          keyExtractor={(item) => String(item.plotId)}
          contentContainerStyle={styles.listContent}
          ListEmptyComponent={
            <View style={styles.emptyBox}>
              <Ionicons name="map-outline" size={38} color={colors.muted} />
              <Text style={[styles.emptyTitle, { color: colors.ink }]}>
                {loading ? 'Loading parking plots…' : 'No matching parking plots'}
              </Text>
              <Text style={[styles.emptySub, { color: colors.muted }]}>
                Try clearing filters or searching another street or district.
              </Text>
            </View>
          }
          renderItem={({ item }) => (
            <Pressable
              onPress={() => void openPlotDetails(item.plotId)}
              style={[
                styles.listCard,
                getCardShadow(isDark),
                { backgroundColor: colors.surface, borderColor: colors.line },
              ]}
            >
              <View style={styles.listCardHeader}>
                <Text style={[styles.listCardTitle, { color: colors.ink }]} numberOfLines={1}>
                  {item.name}
                </Text>
                <View style={[styles.pricePill, { backgroundColor: colors.primarySoft }]}>
                  <Text style={[styles.pricePillText, { color: colors.link }]}>
                    {formatShortVndPill(item.startingFee, item.startingPricingModel)}
                  </Text>
                </View>
              </View>
              <Text style={[styles.listCardAddr, { color: colors.muted }]} numberOfLines={2}>
                {[item.addressLine, item.wardDistrict, item.city].filter(Boolean).join(', ')}
              </Text>
              <View style={styles.listCardFooter}>
                <Text style={[styles.hoursLabel, { color: colors.muted }]}>
                  {item.isOpen24h ? 'Open 24/7' : item.operatingHours}
                </Text>
                <Text style={[styles.detailsLink, { color: colors.link }]}>
                  Fees &amp; Directions ›
                </Text>
              </View>
            </Pressable>
          )}
        />
      )}

      {/* Plot Detail + Fee Calculator Modal Sheet */}
      <Modal
        visible={detailVisible}
        transparent
        animationType="slide"
        statusBarTranslucent
        onRequestClose={() => setDetailVisible(false)}
      >
        <View style={styles.modalOverlay}>
          <Pressable style={styles.modalBackdrop} onPress={() => setDetailVisible(false)} />
          <View
            style={[
              styles.detailSheet,
              { backgroundColor: colors.surface, borderColor: colors.line },
            ]}
          >
            <View style={[styles.sheetHandle, { backgroundColor: colors.line }]} />

            <View style={styles.sheetHeader}>
              <View style={styles.sheetTitleWrap}>
                <Text style={[styles.sheetTitle, { color: colors.ink }]} numberOfLines={2}>
                  {detailLoading ? 'Loading plot details…' : detailPlot?.name || 'Plot Details'}
                </Text>
                {detailPlot?.ownerBusinessName ? (
                  <Text style={[styles.sheetSub, { color: colors.muted }]}>
                    {detailPlot.ownerBusinessName}
                  </Text>
                ) : null}
              </View>
              <Pressable
                onPress={() => setDetailVisible(false)}
                style={[styles.iconCircleBtn, { backgroundColor: colors.surfaceSoft }]}
              >
                <Ionicons name="close" size={18} color={colors.ink} />
              </Pressable>
            </View>

            {detailLoading ? (
              <View style={styles.sheetLoading}>
                <ActivityIndicator size="large" color={colors.primaryDark} />
              </View>
            ) : detailPlot ? (
              <ScrollView
                showsVerticalScrollIndicator={false}
                contentContainerStyle={styles.sheetScroll}
              >
                {/* Status & Hours */}
                <View style={styles.badgesRow}>
                  <View style={[styles.pricePill, { backgroundColor: colors.primarySoft }]}>
                    <Text style={[styles.pricePillText, { color: colors.link }]}>
                      {detailPlot.isOpen24h
                        ? 'Open 24/7'
                        : detailPlot.operatingHours || 'Scheduled Hours'}
                    </Text>
                  </View>
                  {detailPlot.totalCapacity ? (
                    <View style={[styles.pricePill, { backgroundColor: colors.surfaceSoft }]}>
                      <Text style={[styles.pricePillText, { color: colors.muted }]}>
                        {detailPlot.totalCapacity} total spots
                      </Text>
                    </View>
                  ) : null}
                </View>

                {/* Address */}
                <View
                  style={[
                    styles.infoPanel,
                    { backgroundColor: colors.surfaceSoft, borderColor: colors.line },
                  ]}
                >
                  <View style={styles.infoRow}>
                    <Ionicons name="location-outline" size={17} color={colors.danger} />
                    <Text style={[styles.infoText, { color: colors.ink }]}>
                      {[detailPlot.addressLine, detailPlot.wardDistrict, detailPlot.city]
                        .filter(Boolean)
                        .join(', ')}
                    </Text>
                  </View>
                  {detailPlot.contactPhone ? (
                    <View style={styles.infoRow}>
                      <Ionicons name="call-outline" size={16} color={colors.link} />
                      <Text style={[styles.infoText, { color: colors.muted }]}>
                        {detailPlot.contactPhone}
                      </Text>
                    </View>
                  ) : null}
                </View>

                {/* Go to Location CTA */}
                <SpButton
                  title="Go to location"
                  icon="navigate"
                  onPress={() =>
                    void handleGoToLocation(
                      Number(detailPlot.latitude),
                      Number(detailPlot.longitude),
                      detailPlot.name,
                    )
                  }
                />

                {/* Amenities */}
                {detailPlot.amenities.length > 0 ? (
                  <View>
                    <Text style={[styles.blockTitle, { color: colors.ink }]}>Amenities</Text>
                    <View style={styles.amenitiesWrap}>
                      {detailPlot.amenities.map((code) => {
                        const info = amenityMap.get(code);
                        return (
                          <View
                            key={code}
                            style={[
                              styles.amenityTag,
                              { backgroundColor: colors.surfaceSoft, borderColor: colors.line },
                            ]}
                          >
                            <Ionicons
                              name={info?.icon ?? 'checkmark-circle-outline'}
                              size={14}
                              color={colors.link}
                            />
                            <Text style={[styles.amenityText, { color: colors.ink }]}>
                              {info?.label ?? code}
                            </Text>
                          </View>
                        );
                      })}
                    </View>
                  </View>
                ) : null}

                {/* Vehicle Fee Schedule */}
                <View>
                  <Text style={[styles.blockTitle, { color: colors.ink }]}>
                    Vehicle Fees &amp; Rules
                  </Text>
                  <View style={styles.feeList}>
                    {detailPlot.vehicleFees.map((vf) => (
                      <View
                        key={vf.vehicleTypeId}
                        style={[
                          styles.feeRow,
                          { backgroundColor: colors.surfaceSoft, borderColor: colors.line },
                        ]}
                      >
                        <View style={styles.feeRowLeft}>
                          <Text style={[styles.feeVehicleName, { color: colors.ink }]}>
                            {vf.vehicleTypeName || `Vehicle #${vf.vehicleTypeId}`}
                          </Text>
                          <Text style={[styles.feeModel, { color: colors.muted }]}>
                            {vf.pricingModel.replace(/_/g, ' ')}
                            {vf.extraHourFee != null ? ` • +${formatVnd(vf.extraHourFee)}/h` : ''}
                            {vf.dailyMaxFee != null ? ` • Cap ${formatVnd(vf.dailyMaxFee)}/d` : ''}
                          </Text>
                        </View>
                        <Text style={[styles.feeAmount, { color: colors.link }]}>
                          {formatVnd(vf.baseFee)}
                        </Text>
                      </View>
                    ))}
                  </View>
                </View>

                {/* Interactive Fee Estimator */}
                {detailPlot.vehicleFees.length > 0 ? (
                  <View
                    style={[
                      styles.calcCard,
                      { backgroundColor: colors.surfaceSoft, borderColor: colors.line },
                    ]}
                  >
                    <Text style={[styles.blockTitle, { color: colors.ink }]}>
                      Estimate Parking Fee
                    </Text>

                    <ScrollView
                      horizontal
                      showsHorizontalScrollIndicator={false}
                      contentContainerStyle={styles.chipsRow}
                    >
                      {detailPlot.vehicleFees.map((vf) => {
                        const active = calcVehicleId === vf.vehicleTypeId;
                        return (
                          <Pressable
                            key={vf.vehicleTypeId}
                            onPress={() => setCalcVehicleId(vf.vehicleTypeId)}
                            style={[
                              styles.chip,
                              {
                                backgroundColor: active ? colors.primary : colors.surface,
                                borderColor: active ? colors.primary : colors.line,
                              },
                            ]}
                          >
                            <Text
                              style={[
                                styles.chipText,
                                { color: active ? colors.onPrimary : colors.ink },
                              ]}
                            >
                              {vf.vehicleTypeName || `#${vf.vehicleTypeId}`}
                            </Text>
                          </Pressable>
                        );
                      })}
                    </ScrollView>

                    <View style={styles.presetRow}>
                      {DURATION_PRESETS.map((preset) => {
                        const active = durationMinutes === preset.minutes;
                        return (
                          <Pressable
                            key={preset.minutes}
                            onPress={() => setDurationMinutes(preset.minutes)}
                            style={[
                              styles.presetBtn,
                              {
                                backgroundColor: active ? colors.primarySoft : colors.surface,
                                borderColor: active ? colors.primary : colors.line,
                              },
                            ]}
                          >
                            <Text
                              style={[
                                styles.presetText,
                                { color: active ? colors.link : colors.ink },
                              ]}
                            >
                              {preset.label}
                            </Text>
                          </Pressable>
                        );
                      })}
                    </View>

                    <SpButton
                      title="Calculate Fee"
                      variant="secondary"
                      icon="calculator-outline"
                      compact
                      loading={calcLoading}
                      onPress={handleCalculateFee}
                    />

                    {calcError ? (
                      <Text style={[styles.calcError, { color: colors.danger }]}>
                        {calcError}
                      </Text>
                    ) : null}

                    {calcResult ? (
                      <View
                        style={[
                          styles.calcResultBox,
                          { backgroundColor: colors.surface, borderColor: colors.primary },
                        ]}
                      >
                        <View style={styles.calcTotalRow}>
                          <Text style={[styles.calcTotalLabel, { color: colors.muted }]}>
                            Estimated Total
                          </Text>
                          <Text style={[styles.calcTotalValue, { color: colors.link }]}>
                            {formatVnd(calcResult.totalFee)}
                          </Text>
                        </View>
                        {calcResult.breakdown?.map((line, i) => (
                          <View key={`${line.label}-${i}`} style={styles.breakdownRow}>
                            <Text style={[styles.breakdownLabel, { color: colors.muted }]}>
                              {line.label} (×{line.quantity})
                            </Text>
                            <Text style={[styles.breakdownAmt, { color: colors.ink }]}>
                              {formatVnd(line.amount)}
                            </Text>
                          </View>
                        ))}
                        {calcResult.dailyCapSavings > 0 ? (
                          <Text style={[styles.savingsNote, { color: colors.success }]}>
                            Daily cap saved {formatVnd(calcResult.dailyCapSavings)}
                          </Text>
                        ) : null}
                      </View>
                    ) : null}
                  </View>
                ) : null}
              </ScrollView>
            ) : (
              <View style={styles.sheetLoading}>
                <Text style={[styles.calcError, { color: colors.danger }]}>
                  {calcError || 'Plot details unavailable.'}
                </Text>
              </View>
            )}
          </View>
        </View>
      </Modal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: {
    flex: 1,
  },
  topBar: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: SPACING.md,
    paddingVertical: SPACING.sm + 2,
    borderBottomWidth: 1,
    gap: SPACING.sm,
  },
  iconCircleBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    alignItems: 'center',
    justifyContent: 'center',
  },
  topTitleWrap: {
    flex: 1,
  },
  topTitle: {
    fontFamily: FONTS.bold,
    fontSize: 16,
  },
  topCount: {
    fontFamily: FONTS.regular,
    fontSize: 11.5,
  },
  pillBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: SPACING.md,
    paddingVertical: 7,
    borderRadius: RADII.pill,
  },
  pillBtnText: {
    fontFamily: FONTS.semibold,
    fontSize: 12.5,
  },
  filterSection: {
    paddingHorizontal: SPACING.md,
    paddingTop: SPACING.sm,
    paddingBottom: SPACING.sm + 2,
    borderBottomWidth: 1,
    gap: SPACING.sm,
  },
  searchBox: {
    height: 40,
    borderWidth: 1,
    borderRadius: RADII.sm,
    paddingHorizontal: SPACING.md,
    flexDirection: 'row',
    alignItems: 'center',
    gap: SPACING.sm,
  },
  searchInput: {
    flex: 1,
    fontFamily: FONTS.regular,
    fontSize: 13.5,
    paddingVertical: 0,
  },
  chipsRow: {
    gap: SPACING.sm,
    paddingRight: SPACING.md,
  },
  chip: {
    paddingHorizontal: SPACING.md,
    paddingVertical: 6,
    borderRadius: RADII.pill,
    borderWidth: 1,
  },
  chipText: {
    fontFamily: FONTS.semibold,
    fontSize: 12,
  },
  errorBar: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: SPACING.md,
    paddingVertical: SPACING.sm,
    borderBottomWidth: 1,
  },
  errorBarText: {
    flex: 1,
    fontFamily: FONTS.medium,
    fontSize: 12.5,
  },
  retryText: {
    fontFamily: FONTS.bold,
    fontSize: 12.5,
    marginLeft: SPACING.sm,
  },
  mapContainer: {
    flex: 1,
    position: 'relative',
  },
  webView: {
    flex: 1,
  },
  mapLoadingBadge: {
    position: 'absolute',
    top: SPACING.md,
    alignSelf: 'center',
    flexDirection: 'row',
    alignItems: 'center',
    gap: SPACING.sm,
    paddingHorizontal: SPACING.md,
    paddingVertical: 7,
    borderRadius: RADII.pill,
  },
  mapLoadingText: {
    fontFamily: FONTS.semibold,
    fontSize: 12,
  },
  bottomStripWrap: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: SPACING.md,
  },
  bottomStripContent: {
    paddingHorizontal: SPACING.md,
    gap: SPACING.sm + 2,
  },
  stripCard: {
    width: 224,
    borderRadius: RADII.md,
    borderWidth: 1.5,
    padding: SPACING.md,
    gap: 5,
  },
  stripTop: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SPACING.sm,
  },
  pricePill: {
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: RADII.pill,
  },
  pricePillText: {
    fontFamily: FONTS.bold,
    fontSize: 11.5,
  },
  hoursLabel: {
    fontFamily: FONTS.medium,
    fontSize: 11.5,
  },
  stripTitle: {
    fontFamily: FONTS.bold,
    fontSize: 14,
  },
  stripAddr: {
    fontFamily: FONTS.regular,
    fontSize: 12,
  },
  listContent: {
    padding: SPACING.lg,
    gap: SPACING.md,
  },
  listCard: {
    borderRadius: RADII.md,
    borderWidth: 1,
    padding: SPACING.lg,
    gap: 6,
  },
  listCardHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SPACING.sm,
  },
  listCardTitle: {
    flex: 1,
    fontFamily: FONTS.bold,
    fontSize: 15.5,
  },
  listCardAddr: {
    fontFamily: FONTS.regular,
    fontSize: 13,
    lineHeight: 18,
  },
  listCardFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: 2,
  },
  detailsLink: {
    fontFamily: FONTS.bold,
    fontSize: 12.5,
  },
  emptyBox: {
    alignItems: 'center',
    paddingVertical: SPACING.xxl * 2,
    gap: SPACING.sm,
  },
  emptyTitle: {
    fontFamily: FONTS.bold,
    fontSize: 16,
  },
  emptySub: {
    fontFamily: FONTS.regular,
    fontSize: 13,
    textAlign: 'center',
  },
  modalOverlay: {
    flex: 1,
    justifyContent: 'flex-end',
  },
  modalBackdrop: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
    backgroundColor: 'rgba(7, 18, 12, 0.54)',
  },
  detailSheet: {
    maxHeight: '84%',
    borderTopLeftRadius: RADII.lg,
    borderTopRightRadius: RADII.lg,
    borderWidth: 1,
    borderBottomWidth: 0,
    paddingHorizontal: SPACING.xl,
    paddingTop: SPACING.sm,
    paddingBottom: SPACING.xl,
  },
  sheetHandle: {
    width: 40,
    height: 4,
    borderRadius: RADII.pill,
    alignSelf: 'center',
    marginBottom: SPACING.md,
  },
  sheetHeader: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
    gap: SPACING.md,
    marginBottom: SPACING.md,
  },
  sheetTitleWrap: {
    flex: 1,
  },
  sheetTitle: {
    fontFamily: FONTS.bold,
    fontSize: 19,
  },
  sheetSub: {
    fontFamily: FONTS.regular,
    fontSize: 13,
    marginTop: 2,
  },
  sheetLoading: {
    paddingVertical: SPACING.xxl * 2,
    alignItems: 'center',
  },
  sheetScroll: {
    gap: SPACING.lg,
    paddingBottom: SPACING.xl,
  },
  badgesRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SPACING.sm,
  },
  infoPanel: {
    borderRadius: RADII.md,
    borderWidth: 1,
    padding: SPACING.md,
    gap: SPACING.sm,
  },
  infoRow: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: SPACING.sm,
  },
  infoText: {
    flex: 1,
    fontFamily: FONTS.medium,
    fontSize: 13.5,
    lineHeight: 19,
  },
  blockTitle: {
    fontFamily: FONTS.bold,
    fontSize: 14.5,
    marginBottom: SPACING.sm,
  },
  amenitiesWrap: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SPACING.sm,
  },
  amenityTag: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    borderWidth: 1,
    borderRadius: RADII.pill,
    paddingHorizontal: SPACING.md,
    paddingVertical: 5,
  },
  amenityText: {
    fontFamily: FONTS.medium,
    fontSize: 12,
  },
  feeList: {
    gap: SPACING.sm,
  },
  feeRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    borderWidth: 1,
    borderRadius: RADII.sm,
    padding: SPACING.md,
    gap: SPACING.md,
  },
  feeRowLeft: {
    flex: 1,
  },
  feeVehicleName: {
    fontFamily: FONTS.bold,
    fontSize: 13.5,
  },
  feeModel: {
    fontFamily: FONTS.regular,
    fontSize: 12,
    marginTop: 2,
  },
  feeAmount: {
    fontFamily: FONTS.bold,
    fontSize: 14,
  },
  calcCard: {
    borderWidth: 1,
    borderRadius: RADII.md,
    padding: SPACING.md,
    gap: SPACING.md,
  },
  presetRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SPACING.sm,
  },
  presetBtn: {
    paddingHorizontal: SPACING.md,
    paddingVertical: 6,
    borderRadius: RADII.sm,
    borderWidth: 1,
  },
  presetText: {
    fontFamily: FONTS.semibold,
    fontSize: 12.5,
  },
  calcError: {
    fontFamily: FONTS.medium,
    fontSize: 12.5,
  },
  calcResultBox: {
    borderWidth: 1.5,
    borderRadius: RADII.sm,
    padding: SPACING.md,
    gap: 6,
  },
  calcTotalRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: 4,
  },
  calcTotalLabel: {
    fontFamily: FONTS.semibold,
    fontSize: 13,
  },
  calcTotalValue: {
    fontFamily: FONTS.bold,
    fontSize: 18,
  },
  breakdownRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    gap: SPACING.sm,
  },
  breakdownLabel: {
    fontFamily: FONTS.regular,
    fontSize: 12,
    flex: 1,
  },
  breakdownAmt: {
    fontFamily: FONTS.semibold,
    fontSize: 12,
  },
  savingsNote: {
    fontFamily: FONTS.semibold,
    fontSize: 12,
    marginTop: 4,
  },
});
