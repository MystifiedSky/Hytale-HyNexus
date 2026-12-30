# Reload boundaries

The tested edit cycle is stop, rebuild and run. The probe does not replace bytecode or refresh assets. IntelliJ's own debugger may offer HotSwap during a session. It was not verified here. In particular, do not assume a changed manifest, plugin lifecycle code, new field or asset pack will reload automatically. Restart after those edits and verify the new plugin log output.
