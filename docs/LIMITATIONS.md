# What this app can and cannot promise

## GPS accuracy

A phone's GPS does not guarantee five metres. In the open it is often 3-8 m; between buildings, under
trees, indoors and in underground car parks it can be 20-50 m or worse. The app shows the accuracy
the phone reports and warns you when that accuracy is wider than the distance you are looking at, so
a short distance is never presented as certain when it is not.

## Point identity versus position accuracy

Two saved places five metres apart are two places: the app stores both, keeps their exact
coordinates and never merges them. That is about identity, not about whether the phone could measure
the five metres at that moment. When the reported accuracy is worse than the separation, the app says
the separation is not reliable right now.

## The map

The map needs the internet. Without it the map area stays empty and the app says so; the position,
the distance to Point B and the saved places do not need it. Tiles already seen are cached and stay
visible offline.

The OpenStreetMap tile server is donated capacity. It is free and needs no account, but it has no
availability guarantee and it can block traffic that breaks its usage policy. This app follows the
policy: its own user agent, visible attribution, local caching, no bulk downloading, no prefetching.

## Not in this app

No offline map packages, no pedestrian routing, no walking-route distance, no compound path editor,
no walking history. Those are in Point Tracker Egypt, which is a separate app and installs
alongside this one.
