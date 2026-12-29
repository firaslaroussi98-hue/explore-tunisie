# ADR-0029: Finding an activity anywhere in Tunisia

**Status:** Accepted, 2026-12-28. The owner approved the plan of milestone 12 with its eight decisions, marked "owner" here. It replaces the part of
[ADR-0018](0018-look-of-the-public-site.md) and [ADR-0019](0019-search-and-free-dates.md) that shows a search on the drawn sea chart.

## Regions

- A region holds several destinations. Administrators manage it like a destination: end date, history, archive, audit log. Seven are prepared (owner).
- Travelers see a region once an activity is published in it (owner), and no longer when its last provider is suspended. Nobody has to remember to show it.
- A destination needs a region. One that has ended cannot be chosen, but a destination already there stays, and stays on the site.
- The free text that was called region is the governorate, and is called so now.
- The name of a region finds what lies in it. This is looked up during the search and not copied into each activity, so a new name counts at once.
- With more than three destinations the home page shows them by region instead of one by one over the whole screen.

## The map

- MapLibre GL draws it in the browser. The map is two files on our own server, cut from the free world map of Protomaps with the data of OpenStreetMap: Tunisia
  down to the streets (20 MB) and the outline of its neighbours (3 MB). The browser reads only the parts that it shows. No map company hears of a visitor.
- The letters are the ones of the site, and the library joins Arabic letters itself. So the page policy allows nothing new from outside, only a worker of our own.
- The code of the map loads when somebody opens a map (about 400 KB). The list under it has the same activities, for keyboards, screen readers, and browsers that cannot draw it.
- `GET /activities/positions` gives at most 5000 points. Groups are made in the browser. An activity without a meeting point stands in the middle of its destination, in a lighter colour.
- The sea chart of El Haouaria stays on its own page and on its activities (owner).

The files are in the repository, so every build is the same and none depends on another server. They are renewed about once a year, under a new name:

```bash
extract() { docker run --rm -v "$PWD:/out" protomaps/go-pmtiles:v1.31.2 extract https://build.protomaps.com/20261227.pmtiles "/out/$1-20261227.pmtiles" --bbox=$2 --maxzoom=$3; }
cd frontend/traveler-web/src/map
extract tunisia 7.4,30.1,11.8,37.8 12
extract around -6,23,24,45 6
```

## Near me

- The browser asks the visitor, and only after a click. The page rounds the position to two decimals, about one kilometre, before it leaves the device. The service refuses more.
- It is sent in the header `X-Visitor-Position`, never in an address: web servers, traces and browsers write addresses down. The browser asks the service itself, so the server
  that makes the pages never sees it. It is kept in the memory of the open page only: after a reload the visitor chooses again.
- Distances are straight lines, in whole kilometres. There is no index for positions yet: with 5000 activities the database needs less than 0.05 seconds for the slowest such search.
- Only the public site may ask for a position (`Permissions-Policy`); the back office may not.

## Many searches at once

One search at a time was fast, but `load/search.js` with 30 a second among 5000 activities refused a quarter of them. Three rules came out of it:

- A value that is computed from the words or the position stands in a `SELECT` of its own. Otherwise PostgreSQL computes it again for every activity, once it reuses a plan.
- Words that are only spelled alike are looked for in separate searches, not in conditions joined by `OR`, which cannot use the index.
- The number of results comes with the page, in one query.

Now 30 searches a second, a tenth of them all the points of the map, are all answered: 95 of 100 within 0.4 seconds, the slowest in 0.9 (2026-12-29, one laptop
running everything). Opening the map costs the most: 15 a second were fine, but some 30 at the same moment make everybody wait a few seconds.
