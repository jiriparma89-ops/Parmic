set -eu
adb install dist/Parmic-Preview.apk
python3 profile.py clean
