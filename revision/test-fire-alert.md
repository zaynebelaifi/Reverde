# Test Fire Alert Workflow

Migration V11 creates 13 synthetic fire alerts in `fire_hotspot`.

## Schedule

- Source: `TEST-FIRMS`
- First alert: migration application time
- Interval: five minutes
- Final alert: 60 minutes after the first alert
- Count: 13 records

## UI behavior

- The map shows a pulsing fire marker.
- The banner says `TEST FIRE ALERT`.
- The detail card says `Synthetic test alert for UI verification`.
- The source is `TEST-FIRMS`.
- The alert is not a confirmed real incident.

## Verification

1. Open `http://localhost:4200/#/forests`.
2. Confirm the Fire alerts toggle shows the test count.
3. Click the test banner or marker.
4. Confirm coordinates, time, confidence, brightness, and FRP.
5. Confirm the card says it is a synthetic test alert.

The test records are intentionally labelled; they must not be presented as
real NASA FIRMS detections.
