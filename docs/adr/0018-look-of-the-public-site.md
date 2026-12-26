# ADR-0018: The public site shows large photos, and its map is our own sea chart

**Status:** Accepted, 2026-12-26. The owner chose it from two directions.

## Context

The brief asks for two visual directions to choose from and for a map. It also says that new destinations
must be data, not code. A street map from another company sees every visitor and has its own terms.

## Decision

- Direction A: full-width photos, few words, a page that gets darker as it goes down. The font is Alexandria,
  which has Latin and Arabic letters. The back office keeps its plain look.
- The map is a drawing of the real coast in the style of a sea chart: one SVG file from OpenStreetMap data,
  served by us. No map service is called. Marks that would cover each other are moved apart, so the chart
  shows roughly where something is; it does not guide anybody there.
- What a destination shows besides its texts is a folder, `frontend/shared/places/<slug>`: photos in three
  sizes, an upright AVIF copy (`-tall`) of those that open a page, `chart.svg`, and `place.json` with the bounds, place names, descriptions and credits. A
  destination without a folder still works, without photo and chart.
- The licences of the photos (CC BY-SA) and the coastline (ODbL) are met on the page `/credits`.

## Consequences

- A new destination needs a folder and a new build of the two sites, but no change of code.
- Somebody must draw the chart: take the coastline of the area, with plain degrees as coordinates.
- Photos of our own can replace these files one by one.
- Finding the meeting point needs a street map or a link to one; that is a separate decision of the owner.
