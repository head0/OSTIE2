# Block U5 on iPhone: after

iPhone 16e simulator, landscape unless named *portrait*, at half size; the `red-night-*` shot at full size. The `before`
state is [`../screenshots-iphone-fr/`](../screenshots-iphone-fr/README.md). Android is the model
([`../screenshots-u5/`](../screenshots-u5/README.md)).

| Shot | What changed | Why |
| --- | --- | --- |
| `day-map` | The map buttons carry the drawings of `drawings/icons/` | One set of drawings for both phones (D-93, pick 5) |
| `day-wheel` | The same for the wheel: *Area* is a five-sided shape, *Keep the map* a frame with an arrow | Audit 8: the iPhone's *Area* looked like Android's *Keep the map* |
| `day-symbols`, `night-symbols`, `red-night-symbols` | Every symbol of the app is its drawing on a light disc (were emoji, or a plain dot for the hunt); with two units, a plain point and one's own letters | One colour, told by shape in red night (rule 3) |
| `day-panel`, `day-panel-portrait`, `day-panel-nato`, `fr-panel` | The core's four groups under section labels; the name, the text field and *Drop* stay in sight; *Aa* on the empty tile | As Android; an emoji is no part of the interface |
| `day-lines` | The eye is the drawing `ic_eye` | One set |
| `day-share` | The share buttons are `ic_share` | One set |

**Red night:** `tools/design/red_night_pixels.py` on the full-size shots of the map with the symbols, the wheel and the
panel: 0 pixels with green or blue.
