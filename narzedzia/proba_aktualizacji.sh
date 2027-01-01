#!/bin/sh
# Prawdziwa aktualizacja na emulatorze: bez zgody uzytkownika nic sie nie instaluje, po zgodzie nowa wersja sie instaluje i panel wraca na ekran.
# Uzycie: narzedzia/proba_aktualizacji.sh stara.apk nowa.apk   (wersje debug, nowa ma numer 9.9.9)
P=io.github.matisurex.suplus.debug
wersja() { adb shell dumpsys package $P | sed -n 's/^ *versionName=//p' | head -1 | tr -d '\r'; }
widac() { adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q "$P/"; }
koniec() {
  echo "::error::$1"
  adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'
  adb shell uiautomator dump /sdcard/o.xml
  adb exec-out cat /sdcard/o.xml | tr '>' '\n' | grep -oE '(text|package)="[^"]+"' | sort | uniq -c | head -40
  adb logcat -d -s Suplus:V PackageInstaller:V PackageInstallerSession:V InstallStaging:V ActivityTaskManager:V AndroidRuntime:E | tail -60
  adb exec-out screencap -p > proba.png
  exit 1
}
adb shell settings put global hide_error_dialogs 1            # zawieszony ekran startowy emulatora nie zaslania okien
adb shell settings put secure immersive_mode_confirmations confirmed   # podpowiedz Androida o pelnym ekranie zaslania okna
adb install -r "$1" || exit 1
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb push "$2" /data/local/tmp/nowa.apk && adb shell chmod 644 /data/local/tmp/nowa.apk
# swiezo uruchomiony emulator potrafi zaslonic aplikacje wlasnymi oknami, wiec uruchamiamy ja az zostanie na wierzchu
i=0; while [ $i -lt 6 ]; do adb shell am start -W -n $P/io.github.lector81.suplus.MainActivity; sleep 10; widac && break; i=$((i+1)); done
widac || koniec "aplikacja sie nie uruchomila"
echo "przed: $(wersja)"
adb shell run-as $P mkdir -p files
adb shell run-as $P cp /data/local/tmp/nowa.apk files/nowa.apk
# haslo "OK Supla": nagranie z haslem ma je wykryc, zwykla rozmowa nie
for w in haslo zwykle; do
  adb push narzedzia/$w.wav /data/local/tmp/$w.wav && adb shell chmod 644 /data/local/tmp/$w.wav
  adb shell run-as $P cp /data/local/tmp/$w.wav files/$w.wav
  adb shell am broadcast -n $P/io.github.lector81.suplus.ProbaReceiver --es wav $w.wav
done
sleep 15
adb logcat -d -s Suplus:V | grep HASLO
adb logcat -d -s Suplus:V | grep -q "haslo.wav trafien=1" || koniec "haslo OK Supla nie zostalo wykryte"
adb logcat -d -s Suplus:V | grep -q "zwykle.wav trafien=0" || koniec "falszywe wykrycie hasla"
echo "OK haslo dziala"
# nasluch w osobnym procesie: jego awaria nie moze zamknac panelu
adb shell pm grant $P android.permission.RECORD_AUDIO
widac || adb shell am start -W -n $P/io.github.lector81.suplus.MainActivity
PANEL=$(adb shell pidof $P | tr -d '\r')
adb shell am broadcast -n $P/io.github.lector81.suplus.ProbaReceiver --es nasluch tak
i=0; N=""; while [ $i -lt 15 ] && [ -z "$N" ]; do sleep 2; N=$(adb shell pidof $P:nasluch | tr -d '\r'); i=$((i+1)); done
[ -n "$N" ] || koniec "nasluch nie ruszyl w osobnym procesie"
sleep 8
[ "$(adb shell pidof $P:nasluch | tr -d '\r')" = "$N" ] || koniec "nasluch sam sie zamknal"
adb shell run-as $P cat shared_prefs/nasluch-osobno.xml
adb shell run-as $P kill -9 "$N"
sleep 2
# na niektorych obrazach run-as nie moze wyslac sygnalu: wtedy awarie wywoluje sam Android
adb shell pidof $P:nasluch >/dev/null && adb shell am crash "$N"
sleep 4
[ "$(adb shell pidof $P | tr -d '\r')" = "$PANEL" ] || koniec "awaria nasluchu zamknela panel"
adb logcat -d -s Suplus:V | grep "NASLUCH padl" || koniec "panel nie zauwazyl awarii nasluchu"
echo "OK panel przetrwal awarie nasluchu"
adb logcat -c
adb shell am broadcast -n $P/io.github.lector81.suplus.ProbaReceiver
okno() { adb shell uiautomator dump /sdcard/o.xml >/dev/null 2>&1; adb exec-out cat /sdcard/o.xml | tr '>' '\n' | grep -E 'text="(Update|UPDATE|Install|INSTALL)"' | head -1; }
i=0; W=""; while [ $i -lt 20 ] && [ -z "$W" ]; do sleep 2; W=$(okno); i=$((i+1)); done
[ -n "$W" ] || koniec "Android nie zapytal o zgode"
sleep 20
case "$(wersja)" in 9.9.9*) koniec "wersja zainstalowala sie bez zgody";; esac
echo "OK czeka na zgode, nadal: $(wersja)"
adb shell input tap $(echo "$W" | sed 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
i=0; while [ $i -lt 60 ]; do case "$(wersja)" in 9.9.9*) break;; esac; i=$((i+1)); sleep 2; done
case "$(wersja)" in 9.9.9*) echo "OK po zgodzie: $(wersja)";; *) koniec "nowa wersja sie nie zainstalowala";; esac
# obracanie: tablet zostaje poziomo, telefon obraca sie razem z ekranem
ekran() { adb shell dumpsys window displays | sed -n 's/.* cur=\([0-9]*\)x\([0-9]*\).*/\1 \2/p' | head -1 | tr -d '\r'; }
polozenie() {   # $1 = przechylenie (x:y:z czujnika), $2 = pion albo poziom, $3 = opis
  adb emu sensor set acceleration "$1"
  i=0; while [ $i -lt 15 ]; do sleep 2; E=$(ekran); [ -n "$E" ] && { [ "${E% *}" -lt "${E#* }" ] && J=pion || J=poziom; [ $J = "$2" ] && { echo "OK $3: $2 ($E)"; return; }; }; i=$((i+1)); done
  koniec "$3: ekran $E, a mial byc $2"
}
obracanie() {
  adb shell settings put system accelerometer_rotation 0     # automat Androida wylaczony: obraca sama aplikacja
  polozenie 0:9.81:0 poziom "tablet"
  polozenie 9.81:0:0 poziom "tablet obrocony"
  adb shell wm size 1080x2400; adb shell wm density 420; sleep 5
  widac || adb shell am start -W -n $P/io.github.lector81.suplus.MainActivity
  polozenie 0:9.81:0 pion "telefon"
  adb exec-out screencap -p > proba-pion.png
  polozenie 9.81:0:0 poziom "telefon obrocony"
  polozenie 0:9.81:0 pion "telefon z powrotem"
  polozenie -9.81:0:0 poziom "telefon na drugi bok"
  widac || koniec "obracanie zamknelo panel"
}
i=0; while [ $i -lt 20 ]; do widac && { sleep 3; widac && echo "OK panel wrocil na ekran"; adb exec-out screencap -p > proba.png; obracanie; exit 0; }; i=$((i+1)); sleep 2; done
koniec "panel nie wrocil na ekran po aktualizacji"
