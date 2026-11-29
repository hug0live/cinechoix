# Message à TMDB · Brouillon

**Subject — Permission to use a Cloudflare relay for Cineligia**

Hello TMDB team,

I’m developing Cineligia under the name Majoly. It is a free, non-commercial movie discovery app for Android phones and TVs, with no in-app ads, purchases, or paid features.

May I use a small Cloudflare Worker as a backend for the app under the developer API terms? The Worker would keep the application’s read token server-side and expose only rate-limited, read-only requests for movie discovery, search, details, and streaming availability. The app would call those endpoints without requiring a TMDB account. The app would credit TMDB with its approved logo and notice, credit JustWatch for availability, and load artwork from TMDB’s CDN. The relay would not cache API responses.

Could you confirm whether that setup is permitted for a private beta and a possible later free release? Users can also save their own choices locally and export a JSON backup containing movie IDs, titles, and genre IDs. Please let me know whether any additional conditions apply to keeping or exporting those fields.

Thank you,

Majoly · Cineligia
