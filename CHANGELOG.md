# Changelog

Versions follow `major.minor.patch`, set in `gradle.properties` (`tvcal.version`). Build the APK with
`./gradlew apk`: it lands in `dist/` as `TV-Cal-Probe-v<version>.apk`.

## 0.2.2

- Each calibration in the history remembers the camera it was measured with, and shows it next to its
  date. When the history holds calibrations from different cameras, the Calibrate tab says so: they don't
  compare. Calibrations saved before 0.2.2 show no camera.
- Only the 5 newest unreadable calibration files kept aside (`camera.json.bad-...`) are kept, so they don't
  pile up when the saved file can't be read again and again.

## 0.2.1

- The guided calibration remembers the camera it was measured with. If the camera picked on the Measure
  tab changes in the middle of a calibration, the Calibrate tab says so and offers to start over with it,
  instead of mixing readings from two cameras.
- A saved calibration that can't be read is kept aside with the date and time in its name
  (`camera.json.bad-20261215-090000`), so a second one never replaces the first.
- A relative `storeFile` in `keystore.properties` is taken from the project root, not from `app/`.
- The camera picked on the Measure tab is the meter for Calibrate and Live too (they used the first
  camera always, so a DNG imported for another camera did nothing there).
- The Calibrate tab says when the calibration can't be saved, or when the saved one can't be read (that
  file is then kept aside instead of being overwritten). Saving replaces the file in one step.
- The release is signed with a release key from `keystore.properties` (see the README); the debug key is
  only a fallback, with a warning.
- Unit tests for the app module: saving and loading the calibration, the camera choice, brands.

## 0.2.0

- **Your TV**: choose the brand in the Set up step (LG, Samsung, Sony, TCL, Hisense, Panasonic, Philips,
  Vizio, Toshiba, Sharp, Roku TV or Other), from upstream's brand list. It sets the picture settings to
  make, the menu paths, the white-balance names (Gain / Offset, Bias, Cutoff) and the colour menu's names.
- The colour menu type is the brand's usual (Samsung: Red / Green / Blue sliders; the rest: Hue /
  Saturation / Luminance) and can be changed, as can the multipoint menu. Red / Green / Blue slider
  menus get their own bars and the "out of reach" note, as in the iOS app.
- A gamut check after Before: colours far outside their targets the same way point to a setting.
- The TV is saved with the calibration; the Live tab follows it.

## 0.1.0

The first numbered version.

- **Calibrate**: the guided calibration, as in the iOS app. Set up, Before, Bright end, Dark end, Check,
  Colours and After, on the phone camera or a demo TV.
- **Progress is saved** after every change, and taken up on the next launch: the step you were on, the
  rounds measured, the colours done, and the demo TV's settings. The camera and the demo TV each keep
  their own calibration. Finished calibrations stay in a history (Set up step).
- **Live**: one pattern read live, with the white-balance and colour bars.
- **Camera reference**: correct the camera's colour on a white known to be D65 (Filmmaker Mode).
- **Measure** and **Camera**: RAW readings with a CSV log, DNG import, and the camera report.
- Patterns: the SDR pattern pack (`patterns/pack/`) for a USB stick; Before / Check / After use the
  Quick check video on YouTube.
