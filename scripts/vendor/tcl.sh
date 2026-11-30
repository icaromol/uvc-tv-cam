# TCL (Google TV): lets the system restart the service after TCL's process killer stops it.
# Undo: adb shell appops set <pkg> APP_AUTO_START default
"${ADB[@]}" shell appops set "$PKG" APP_AUTO_START allow || echo "note: APP_AUTO_START not supported on this firmware"
