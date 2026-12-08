# Point Tracker Online 1.0.2

Adds place search, the map screen you can read at a glance, sharing, and a saved place you can edit.

- **Search a place by name.** Type a street or a place name, tap Search, and pick from the results.
  A result becomes the destination, or the start of the trip if you chose that. The search runs when
  you tap Search and never while you type, which is what the map server's rules require, and a
  search you already made is answered from the phone instead of being sent again.
- **The map screen.** The search field sits at the top of the map with the map underneath it. Share,
  the directions arrow and the location pin float on the right. A sheet at the bottom names the
  place the screen is about, with the distance from A, the walking time and the two ends of the
  trip. Map, Places and Settings stay along the bottom.
- **The location pin names where you are.** Tapping it brings the map back to you and asks the
  place server what the spot you are standing on is called, so the sheet reads the name of the
  place, not only the coordinates. The coordinates are rounded before the question is asked, so
  standing still never repeats it, and if the name cannot be fetched the sheet says so and keeps the
  coordinates rather than going blank.
- **Share sends something the other person can use.** The name if there is one, the coordinates,
  and an OpenStreetMap link that opens at that point. Nothing else.
- **A saved place opens and can be edited**: its name, its category, its notes, and its latitude and
  longitude. A coordinate that is not a coordinate is refused instead of stored.
- **The place search server** is OpenStreetMap's Nominatim: free, no account, no key, no card. One
  request a second at most, an identifying user agent, results kept on the phone, and the server
  address itself can be changed in Settings without a new build.

Everything else is unchanged: no account, no card, no analytics, still free, and your position, your
saved places, the distance and the compass keep working with no internet at all.

Not in this app: offline map packages, turn-by-turn directions, compound path editing and walking
history. Those stay in Point Tracker Egypt.
