# GlassDepth online catalog

The app downloads `catalog/catalog.json` from this repo and shows every wallpaper in it on the
Wallpapers tab, next to the built-in ones. **Adding a wallpaper = uploading files here. No app update needed.**

## One wallpaper = one folder

```
catalog/packs/<id>/bg.jpg        the full photo or artwork (about 1080 x 2400, JPG, under 1 MB)
catalog/packs/<id>/fg.png        the subject only, transparent background (same size as bg.jpg)
catalog/packs/<id>/preview.jpg   small tile image (about 360 x 800, under 100 KB)
```

`fg.png` is optional. Without it the wallpaper is flat (no depth).
Make fg.png with any background remover. Or add the photo in the app (My photos), which cuts it out for you.

## Add it to catalog.json

```json
{
  "version": 1,
  "wallpapers": [
    {
      "id": "misty-peak",
      "name": "Misty Peak",
      "category": "Nature",
      "style": 8,
      "color": "#FFFFFF",
      "y": 32,
      "effect": 0,
      "new": true
    }
  ]
}
```

| field    | meaning |
|----------|---------|
| id       | folder name, letters/numbers/dashes, never change it |
| name     | shown under the tile |
| category | any text. Each new text becomes a new filter chip in the app |
| style    | clock look: 0 Tall, 1 Stack, 2 Fade, 3 Thin, 4 Script, 5 Glass, 6 iOS, 7 iOS serif, 8 Tall fill, 9 Split, 10 Outline stack, 11 Pixel, 12 Tilt |
| color    | clock colour, like #FFFFFF |
| y        | clock height, 0 to 100 (32 is near the top third) |
| effect   | 0 none, 1 rain, 2 snow, 3 sakura, 4 fireflies, 5 twinkle |
| new      | true shows a NEW badge |

Optional: `preview`, `bg`, `fg` can hold full https links or other paths if you host images elsewhere.

## Rules
- Only upload images you made or have the right to use. Do not use other people's characters or artwork.
- The repo must be **public**, because the app reads these files from raw.githubusercontent.com.
- The app refreshes the list when it opens (at most every 10 minutes).
