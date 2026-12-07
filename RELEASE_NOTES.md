# Point Tracker Online 1.0.1

Adds the walking route, and the line between the two points, to the online Point Tracker.

- **A drawn line from Point A to Point B.** A dotted blue line on the map, updating as either point
  moves. Point B is now the red teardrop pin, and Point A is the green dot on your position.
- **A real walking route along the streets**, drawn as a dotted blue line with a small pill on it
  showing the walking time in minutes. The route distance and walking time appear in the card above
  the straight-line distance, which stays as the secondary figure.
- **The routing server** is the public Valhalla server run by FOSSGIS: free, no account, no key, no
  card. Its terms ask for an identifying user agent, the OpenStreetMap credit, and no more than one
  request a second; the app asks once when the two points change and keeps the answer.
- **Quiet fallback.** If the routing server is slow, down, or has no route between the two points,
  the app keeps the straight line, the compass and everything else, and shows one short line saying
  the walking route is not available. No error dialog, no broken screen.
- **A start point you choose yourself.** After picking a destination, you can pick the start on the
  map instead of using your own position. The card then says in orange that Point A is a point you
  picked and not where you are, your real position stays visible as a blue dot, and one tap on "Use
  my position" puts Point A back where it belongs. The walking route and its time are worked out
  from whichever Point A is active.
- **Saved places**: tapping a saved place, or its Set as B button, makes it the destination.

Everything else is unchanged: no account, no card, no analytics, still free, and the position, the
saved places, the distance and the compass keep working with no internet at all.

Not in this app: offline map packages, turn-by-turn directions, compound path editing and walking
history. Those stay in Point Tracker Egypt.
