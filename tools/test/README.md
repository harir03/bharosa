# tools/test

- `faults.ps1`: switches common faults on and off over adb (Data Saver, DND, font size, brightness, screen timeout, thermal override). Run `save` first and `restore` after. Not run yet.
- `maestro/fix_dnd.yaml`: template Maestro flow for one Fix recipe. Needs the app and its debug "test request" button first.

See docs/TESTING_TOOLS.md for what each tool can and can't tell you, and which recipes need a real vivo or iQOO phone.
