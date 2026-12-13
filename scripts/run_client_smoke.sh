#!/usr/bin/env bash
# Run under xvfb-run on the Ubuntu CI runner.
set -euo pipefail
export SDL_VIDEO_DRIVER=x11 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
export XDG_RUNTIME_DIR
XDG_RUNTIME_DIR=$(mktemp -d)
trap 'rm -rf "$XDG_RUNTIME_DIR"' EXIT
icds=(/usr/share/vulkan/icd.d/lvp_icd*.json)
[[ -r ${icds[0]} ]] || { echo 'Missing Lavapipe ICD' >&2; exit 1; }
export VK_DRIVER_FILES=${icds[0]}
./gradlew -PtaczClientSmoke runClientGameTest --console=plain --stacktrace --no-daemon
log=build/run/clientGameTest/logs/latest.log
grep -F 'Using graphics backend Vulkan' "$log"
grep -F 'PORT_CATALOG: client loaded 229 indexes' "$log"
grep -F 'PORT_SMOKE_CLIENT: world closed' "$log"
test -s build/run/clientGameTest/screenshots/0000_tacz_held_default_gun.png
