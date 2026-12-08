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

## The walking route

The walking route comes from the public Valhalla server run by FOSSGIS, which is donated capacity:
free, no account, no key, and no promise that it stays up. Its terms ask for a user agent that names
the app, an X-Client-Id header, the OpenStreetMap credit, and at most one routing request per second.
Every request carries `User-Agent: PointTrackerOnline/1.0.1` and
`X-Client-Id: github.com/YoussefMusic-dev/point-tracker-online`, the app's own address rather than an
invented domain.

The app asks once when the two points change, waits 1.2 seconds after the last change so a settling
position does not fire a request per fix, never sends two routing requests less than two seconds
apart, and keeps the answer so the same pair of points is never asked for twice. Moving the map,
zooming and dragging Point B around never sends a request by itself.

When the server is slow, unreachable, or has no walking route between the two points, the app keeps
the straight line, the compass, the distance and every saved place, and says in one short line that
the walking route is not available. Nothing is blocked and nothing is lost.

A walking route is a suggestion from OpenStreetMap data, not a survey. It can take a road that is
closed, cross a place that is fenced off, or miss a shortcut only locals know.

## A start point you picked yourself

Point A can be a point you chose on the map instead of your own position. When it is, the card says
so in orange, your real position stays on the map as a blue dot, and "Use my position" puts Point A
back in one tap. The chosen point lasts until you change it or close the app; it is never restored
on the next launch, so a chosen A cannot be mistaken for your position after a restart.

## Not in this app

No offline map packages, no turn-by-turn directions, no compound path editor, no walking history.
Those are in Point Tracker Egypt, which is a separate app and installs alongside this one.
