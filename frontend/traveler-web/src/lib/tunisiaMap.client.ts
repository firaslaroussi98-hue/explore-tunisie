import arabicLetters from '@fontsource-variable/alexandria/files/alexandria-arabic-wght-normal.woff2?url';
import otherLatinLetters from '@fontsource-variable/alexandria/files/alexandria-latin-ext-wght-normal.woff2?url';
import latinLetters from '@fontsource-variable/alexandria/files/alexandria-latin-wght-normal.woff2?url';
import { layers, namedFlavor } from '@protomaps/basemaps';
import { addProtocol, LngLatBounds, Map as Drawing, NavigationControl, setWorkerUrl, type GeoJSONSource, type StyleSpecification } from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import worker from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url';
import { Protocol } from 'pmtiles';
import type { ActivityPosition } from '@shared/api/types';
import type { Language } from '@shared/languages';
import around from '@/map/around-20261227.pmtiles?url';
import tunisia from '@/map/tunisia-20261227.pmtiles?url';

/**
 * The map of the country (ADR-0029). Everything comes from our own server: the map file, its letters and its worker. The file is read
 * in small parts, only where somebody looks. This module is large, so it loads when a map is shown, and never on the server.
 */
setWorkerUrl(new URL(worker, location.href).href);
addProtocol('pmtiles', new Protocol().tile);

const whole: [number, number, number, number] = [7.4, 30.1, 11.8, 37.8];
/** The most detailed level in the file. Further in, it is only drawn larger. */
const detail = 12;
/** Beyond it a group is one place, and opens as a list. */
const groupsUntil = 13;
/** Seconds that somebody looks at an empty map before we say that it failed. */
const patience = 45;

const letters = [
  { url: arabicLetters, 'unicode-range': ['U+0600-06FF', 'U+0750-077F', 'U+0870-08FF', 'U+FB50-FDFF', 'U+FE70-FEFC'] },
  { url: otherLatinLetters, 'unicode-range': ['U+0100-02FF', 'U+1E00-1EFF'] },
  { url: latinLetters },
];

function style(language: Language): StyleSpecification {
  const look = { ...namedFlavor('light'), background: '#cde5f1', water: '#cde5f1', earth: '#f7f5ef', ocean_label: '#08627c', city_label: '#16283a' };
  const drawn = layers('country', look, { lang: language })
    // Signs need pictures that we do not bring, and shops only hide the activities.
    .filter(({ id }) => !['pois', 'roads_shields', 'roads_oneway', 'address_label'].includes(id));
  for (const layer of drawn) {
    if (layer.type !== 'symbol' || !layer.layout) continue;
    delete layer.layout['icon-image'];
    // One language: the map gives up to four, one below the other.
    layer.layout['text-field'] = ['coalesce', ['get', `name:${language}`], ['get', 'name']];
  }
  // The neighbours have only land and sea, without names. Without them the sea would begin at the edge of our file.
  const neighbours = layers('around', look, { lang: language }).filter(({ id }) => ['earth', 'landcover', 'water'].includes(id))
    .map((layer) => ({ ...layer, id: `around-${layer.id}` }));
  return {
    version: 8,
    'font-faces': Object.fromEntries(['Noto Sans Regular', 'Noto Sans Medium', 'Noto Sans Italic', 'Noto Sans Devanagari Regular v1'].map((name) => [name, letters])),
    sources: Object.fromEntries(Object.entries({ around, country: tunisia }).map(([name, file]) =>
      [name, { type: 'vector', url: `pmtiles://${new URL(file, location.href).href}` }])),
    layers: [...drawn.filter(({ type }) => type === 'background'), ...neighbours, ...drawn.filter(({ type }) => type !== 'background')],
  };
}

interface Options {
  language: Language;
  positions: ActivityPosition[];
  /** Words of the controls. */
  words: Record<string, string>;
  onChoose: (activities: string[]) => void;
  onReady: () => void;
  /** It did not appear in time, for example because its worker could not be loaded. */
  onFailed: () => void;
}

/** Throws when the browser cannot draw it. */
export function drawMap(container: HTMLElement, { language, positions, words, onChoose, onReady, onFailed }: Options): () => void {
  const edges = new LngLatBounds();
  for (const { longitude, latitude } of positions) edges.extend([longitude, latitude]);
  const map = new Drawing({
    container,
    style: style(language),
    bounds: edges.isEmpty() ? whole : edges,
    fitBoundsOptions: { padding: 50, maxZoom: 11 },
    maxBounds: [whole[0] - 3, whole[1] - 2, whole[2] + 3, whole[3] + 2],
    maxZoom: detail + 4,
    // One finger and the wheel still move the page.
    cooperativeGestures: true,
    dragRotate: false,
    pitchWithRotate: false,
    attributionControl: false,
    locale: words,
  });
  map.touchZoomRotate.disableRotation();
  map.keyboard.disableRotation();
  map.addControl(new NavigationControl({ showCompass: false }), language === 'ar' ? 'top-left' : 'top-right');

  // A single missing part is also an error, so errors do not count. A page in the background draws nothing, so that time does not count.
  let waited = 0;
  const waiting = setInterval(() => {
    if (document.hidden || ++waited < patience) return;
    remove();
    onFailed();
  }, 1000);
  let removed = false;
  const remove = () => {
    clearInterval(waiting);
    if (!removed) map.remove();
    removed = true;
  };

  map.on('load', () => {
    clearInterval(waiting);
    map.addSource('activities', {
      type: 'geojson',
      cluster: true,
      clusterRadius: 44,
      clusterMaxZoom: groupsUntil,
      data: {
        type: 'FeatureCollection',
        features: positions.map(({ id, longitude, latitude, ofPlace }) => ({
          type: 'Feature', properties: { id, ofPlace: !!ofPlace }, geometry: { type: 'Point', coordinates: [longitude, latitude] },
        })),
      },
    });
    const edge = { 'circle-stroke-width': 2, 'circle-stroke-color': '#ffffff' } as const;
    map.addLayer({
      id: 'groups', type: 'circle', source: 'activities', filter: ['has', 'point_count'],
      paint: { ...edge, 'circle-color': '#a8175f', 'circle-radius': ['step', ['get', 'point_count'], 17, 10, 21, 100, 26, 1000, 32] },
    });
    map.addLayer({
      id: 'numbers', type: 'symbol', source: 'activities', filter: ['has', 'point_count'],
      layout: { 'text-field': ['get', 'point_count_abbreviated'], 'text-font': ['Noto Sans Medium'], 'text-size': 14, 'text-allow-overlap': true },
      paint: { 'text-color': '#ffffff' },
    });
    map.addLayer({
      id: 'activities', type: 'circle', source: 'activities', filter: ['!', ['has', 'point_count']],
      paint: { ...edge, 'circle-color': ['case', ['get', 'ofPlace'], '#d987ae', '#a8175f'], 'circle-radius': 11 },
    });
    for (const layer of ['groups', 'activities']) {
      map.on('mouseenter', layer, () => { map.getCanvas().style.cursor = 'pointer'; });
      map.on('mouseleave', layer, () => { map.getCanvas().style.cursor = ''; });
    }
    map.on('click', 'activities', ({ features }) => onChoose([...new Set((features ?? []).map(({ properties }) => String(properties.id)))]));
    map.on('click', 'groups', ({ features }) => {
      const group = features?.[0];
      if (group?.geometry.type !== 'Point') return;
      const { cluster_id: number, point_count: size } = group.properties;
      const center = group.geometry.coordinates as [number, number];
      const source = map.getSource<GeoJSONSource>('activities')!;
      void source.getClusterExpansionZoom(number).then(async (zoom) => {
        if (zoom <= groupsUntil) return void map.easeTo({ center, zoom });
        onChoose((await source.getClusterLeaves(number, size, 0)).map(({ properties }) => String(properties?.id)));
      });
    });
    onReady();
  });
  return remove;
}
