#!/usr/bin/env bash
# Run under xvfb-run on the Ubuntu CI runner.
set -euo pipefail
export SDL_VIDEO_DRIVER=x11 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
export XDG_RUNTIME_DIR
XDG_RUNTIME_DIR=$(mktemp -d)
trap 'rm -rf "$XDG_RUNTIME_DIR"' EXIT
backend=${1:-Vulkan}
case "$backend" in
    Vulkan)
        icds=(/usr/share/vulkan/icd.d/lvp_icd*.json)
        [[ -r ${icds[0]} ]] || { echo 'Missing Lavapipe ICD' >&2; exit 1; }
        export VK_DRIVER_FILES=${icds[0]}
        ;;
    OpenGL)
        # Simulate a machine without a Vulkan ICD. Don't allow a silent Vulkan run.
        export VK_DRIVER_FILES="$XDG_RUNTIME_DIR/no-vulkan.json"
        # SDL 3 needs EGL for the Xvfb software context (same as the 26.3 graphics job).
        export SDL_VIDEO_FORCE_EGL=1
        python3 -c 'import ctypes; ctypes.CDLL("libEGL.so.1"); ctypes.CDLL("libGL.so.1")'
        ;;
    *) echo 'Expected Vulkan or OpenGL' >&2; exit 2 ;;
esac
./gradlew -PtaczClientSmoke -PtaczSmokeBackend="${backend,,}" runClientGameTest --console=plain --stacktrace --no-daemon
run=build/run/clientGameTest
log=$run/logs/latest.log
grep -F 'Using graphics backend' "$log" | sed 's/^/::notice::/'
grep -F "Using graphics backend $backend" "$log"
grep -F 'PORT_CATALOG: client loaded 229 indexes' "$log"
grep -F 'PORT_SMOKE_CLIENT: refit input contexts passed' "$log"
grep -F 'PORT_SMOKE_CLIENT: world closed and reopened with fresh mask' "$log" | sed 's/^/::notice::/'
test -s "$run/screenshots/0000_tacz_held_default_gun.png"
test -s "$run/screenshots/0001_tacz_refit.png"
grep -F 'PORT_DEPTH: idle lens occlusion passed' "$log" | sed 's/^/::notice::/'
for marker in 'PORT_AMG10: all three' 'PORT_LENS_SCALE:' 'PORT_THERMAL_DYNAMIC:' 'PORT_THERMAL_SLIME:' 'PORT_LENS:' 'PORT_DEPTH: released old mask'; do
    grep -F "$marker" "$log" | sed 's/^/::notice::/'
done
if grep -F 'Pipeline prewarm:' "$log" | grep -F 'FAILED ('; then
    echo '::error::Custom pipeline compilation failed'
    exit 1
fi
# Loom clears the client directory before the next backend.
mkdir -p "build/smoke/$backend"
cp "$log" "$run"/screenshots/*.png "build/smoke/$backend/"
