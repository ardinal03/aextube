# AEXTube Custom Playlist Hub Catalog (`catalog.json`)

You can host your own static `catalog.json` on GitHub Raw, GitHub Pages, or any HTTPS server and add it in **AEXTube → Playlist Hub → Custom Repo** (or push it from your phone via **LAN QR**).

## Schema Example

```json
{
  "name": "AEXTube Community Hub",
  "playlists": [
    {
      "id": "id-fta",
      "name": "Indonesia Live TV",
      "description": "Public Free-to-Air national & regional channels",
      "badge": "ID",
      "url": "https://iptv-org.github.io/iptv/countries/id.m3u",
      "epgUrl": ""
    },
    {
      "id": "news-fta",
      "name": "World News 24/7",
      "description": "International FTA news channels",
      "badge": "NEWS",
      "url": "https://iptv-org.github.io/iptv/categories/news.m3u"
    }
  ]
}
```

## Notes
- Only `http://` and `https://` playlist and EPG URLs are accepted.
- Catalog responses are capped at **2 MB** for 1GB STB memory safety.
- Nothing in a catalog is auto-installed; channels are only imported when the user explicitly clicks **Install**, and can be removed in one click anytime.
