# Strap battery forecast

Under **Strap → Strap battery**, enable battery history. The estimate uses percentage points per observed discharge hour, blended across workouts and ordinary use. It needs a drop of three points over at least six hours. It ignores charging, increases and intervals across reconnections or gaps longer than eight hours. A stale reading, charging, a clock reversal or a projection over 60 days hides the forecast.

Days left refers to the projected time to empty. The earlier suggested charge time keeps a 10% reserve. The display recalculates while the sheet is visible without querying the strap.
