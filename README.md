# My Music Video Channel — Amazon Fire TV & Android TV (v3)

Native Kotlin + Jetpack Compose for TV + Media3 ExoPlayer app for Amazon Fire TV and Android TV.

## What's Fixed in v3
- **Multi-Genre Rows (`FeedRepository.kt`):** Automatically parses every genre/tag from `https://api.npoint.io/484f82225afad663a9c5.json` (excluding generic `"Music"` umbrella tags) so Dance, Country, Pop, Rock, Hip-Hop, R&B, and all other genres appear as separate rows.
- **Unclipped Hero Banner (`MainActivity.kt`):** Properly fits the song title, description, metadata line, and white **More Details** button on both 1080p Fire TVs and smaller phone screens.
