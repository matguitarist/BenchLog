#!/bin/zsh
# Screens of a test copy of BenchLog Android on a connected Pixel, on a throwaway store with sample data.
# The test copy (.test) is uninstalled at the end. The Debug app (.debug) is never touched.
# Usage: tools/snap-android.sh [pages]   e.g. repairs,detail,customers,parts,settings
# NIGHT=no or NIGHT=yes picks light or dark for the test copy alone.
set -u
export ANDROID_SERIAL=${ANDROID_SERIAL:-$(adb devices -l | awk '/model:Pixel/ {print $1; exit}')}
[[ -n $ANDROID_SERIAL ]] || { print "FAIL connect a Pixel, or set ANDROID_SERIAL"; exit 1; }
shots=${SHOTS:-/tmp/BenchLog-android}
pkg=io.github.matguitarist.benchlog.test
(cd ${0:A:h}/../android && JAVA_HOME=/opt/homebrew/opt/openjdk@21 PATH=/opt/homebrew/opt/openjdk@21/bin:$PATH ./gradlew -q -PtestCopy :app:assembleDebug) || exit 1
adb install -r ${0:A:h}/../android/app/build/outputs/apk/debug/app-debug.apk >/dev/null || exit 1
pages=(${(s:,:)${1:-repairs,detail,customers,parts,settings}})
mkdir -p $shots
if [[ -n ${NIGHT:-} ]]; then
  adb shell am start -W -n $pkg/io.github.matguitarist.benchlog.MainActivity --es store snap.db --es night $NIGHT >/dev/null
  perl -e 'select(undef,undef,undef,2)'
  adb shell am force-stop $pkg
fi
for page in $pages; do
  adb shell am force-stop $pkg
  adb shell run-as $pkg rm -f databases/snap.db databases/snap.db-journal
  if [[ -n ${NIGHT:-} ]]; then
    adb shell am start -W -n $pkg/io.github.matguitarist.benchlog.MainActivity --es store snap.db --es seed 1 --es page $page --es night $NIGHT >/dev/null
  else
    adb shell am start -W -n $pkg/io.github.matguitarist.benchlog.MainActivity --es store snap.db --es seed 1 --es page $page >/dev/null
  fi
  perl -e 'select(undef,undef,undef,2)'
  if ! adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' | grep -q $pkg; then
    print "SKIP $page: BenchLog isn't in front"
    continue
  fi
  if ! adb shell dumpsys window | grep -m1 mCurrentFocus | grep -q $pkg; then
    print "SKIP $page: something is over BenchLog"
    continue
  fi
  adb exec-out screencap -p > $shots/raw.png
  if ! adb shell dumpsys window | grep -m1 mCurrentFocus | grep -q $pkg; then
    rm -f $shots/raw.png
    print "SKIP $page: BenchLog left the front during the shot"
    continue
  fi
  mv $shots/raw.png $shots/$page.png
  print "SHOT $shots/$page.png"
done
rm -f $shots/raw.png
adb uninstall $pkg >/dev/null
