#!/bin/sh
# Sets the build number to the current time (yymmddHHMM), so that two uploads to App Store Connect never collide.
# Run it before Product > Archive. MARKETING_VERSION is left alone.
cd "$(dirname "$0")" || exit 1
n=$(date +%y%m%d%H%M)
sed -i '' "s/CURRENT_PROJECT_VERSION = [0-9]*;/CURRENT_PROJECT_VERSION = $n;/" OSTIE.xcodeproj/project.pbxproj
echo "Build number: $n"
