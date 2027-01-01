# OneHome – Supla na tablecie, na dużym ekranie

![Suplus – Supla na tablecie, na dużym ekranie](grafiki/baner.png)

**Nieoficjalny panel [SUPLA](https://www.supla.org) na tablet z Androidem.** Łączy się z SUPLA Cloud tak jak aplikacja na telefonie, ale pokazuje cały dom
na jednym, dużym ekranie: na ścianie, na biurku albo na starym tablecie z szuflady. Nie potrzebuje serwera w domu i jest darmowy.

> OneHome (do wersji 0.14 „Suplus Dom”) to odmiana [Suplusa](https://github.com/Lector81/Suplus) z kamerami UniFi Protect i pompą ciepła NIBE. Instaluje się obok oryginału i pobiera aktualizacje z tego repozytorium.

**[Pobierz najnowszą wersję](https://github.com/MatiSurex/Suplus/releases/latest/download/Suplus.apk)** · [Co nowego](ZMIANY.md) · [Instalacja](#instalacja) · [Pierwsze uruchomienie](#pierwsze-uruchomienie) · [Kilka tabletów](#ten-sam-układ-na-kilku-urządzeniach) · [Wesprzyj projekt](#wesprzyj-projekt)

![Najważniejsze ekrany Suplusa](grafiki/pokaz.gif)

> **Status (0.6.4):** wymaga Androida 8.0 lub nowszego. Użytkownicy sprawdzili go między innymi na Androidzie 10, 12, 15 i 16, na panelu Dahua oraz na telewizorze z Androidem. Projekt szybko się rozwija, więc zdarzają się błędy.
> Na tablet z Androidem 6 lub 7 jest osobna wersja próbna: [Suplus beta 0.7.0](https://github.com/Lector81/Suplus/releases/tag/v0.7.0-beta1).
> Zgłaszaj je w [Issues](https://github.com/Lector81/Suplus/issues) albo w [wątku na forum](https://forum.supla.org/viewtopic.php?t=19324).

## Co potrafi

### Sterowanie

- **Bramy, furtki i drzwi:** dotykasz kafelka i potwierdzasz w oknie. Tam też jest impuls. Ikona i jej kolor pokazują, czy brama jest zamknięta, uchylona czy otwarta. Gdy brama z dwoma czujnikami jest w połowie drogi, panel ostrzega, że impuls może ją zatrzymać.
- **Rolety:** pasek albo okno z roletą, którą przesuwasz palcem. Okno może być wszędzie albo tylko poza ekranem głównym. Działają też żaluzje, markizy, zasłony i ekrany.
- **Światła i włączniki:** jasność, barwa bieli i kolor, małe albo duże kafelki.
- **Gniazdka z licznikiem:** stan licznika albo zużycie za 24 h, 7 lub 30 dni, moc, napięcie i natężenie. Sam ustawiasz, co jest pierwsze na kafelku, np. aktualna moc w watach.
- **Termostaty:** temperatura co 0,5° albo 0,1°, tryb program / ręcznie / wyłączony oraz informacja, czy grzeją, chłodzą, czy czekają, także w procentach.
- **Urządzenia przypisane do termostatu** na jego kafelku: pompa, źródło ciepła, dodatkowy termometr i czujnik okna. Termostat podrzędny ma własny kafelek.
- **Zawory:** także na zwykłym przekaźniku. Widać zalanie, ręczne zamknięcie i problem z silnikiem. Przed otwarciem takiego zaworu panel ostrzega i pyta.
- **Sceny i grupy** z SUPLA Cloud, w zakładkach i na ekranie głównym.

<table>
<tr><td><img src="docs/ekran-rolety-okna.png" alt="Okna z roletami"></td><td><img src="docs/okno-koloru.png" alt="Kolor światła"></td></tr>
<tr><td><img src="docs/ekran-przypisane-klimat.png" alt="Termostaty i temperatury"></td><td><img src="docs/ekran-grupy.png" alt="Grupy z SUPLA"></td></tr>
</table>

### Odczyty

- **Czujniki** otwarcia, ruchu i zalania na własnych kafelkach. Zadziałanie widać po kolorowej ramce, a brak łączności po pomarańczowym wykrzykniku.
- **Liczniki energii:** moc, napięcie i prąd, każda faza osobno, energia pobrana i oddana.
- **Woda, gaz i ciepło** oraz kanały ogólnego przeznaczenia z jednostką z SUPLA Cloud.
- **Temperatura i wilgotność.** Gdy czujnik milczy, widać ostatni odczyt z godziną.
- **Bateria** czujników, które podają SUPLI jej poziom.
- **Miasto i pogoda** na górze ekranu, z temperaturą z internetu albo z własnego termometru w SUPLA. Po dotknięciu: prognoza godzinowa na 7 dni.

<table>
<tr><td><img src="docs/ekran-czujniki-kafelki.png" alt="Czujniki i liczniki"></td><td><img src="docs/okno-licznika.png" alt="Gniazdko z licznikiem"></td></tr>
</table>

### Wywóz śmieci

Integracje → Wywóz śmieci → **Wczytaj harmonogram PDF**. Panel rozpoznaje tabelę z kolumną „Frakcja” i miesiącami, taką jak w harmonogramach COM-D. Najbliższy wywóz widać na ekranie Dom i w zakładce Śmieci. Plik nie opuszcza tabletu.

### Opłaty

Zakładka Opłaty to lista rachunków z terminami i kalendarz miesiąca. Najbliższą opłatę widać na ekranie Dom, a panel przypomina o niej przed terminem. Rachunki są zapisane tylko na tablecie.

Zakładka Przeglądy działa tak samo dla rzadkich terminów: przeglądów i ubezpieczeń aut, pompy ciepła czy kominiarza. Przypomina 3 tygodnie wcześniej, także przy zamkniętej aplikacji. Opłaty, przeglądy i harmonogram śmieci można zapisać do pliku i wczytać na innym urządzeniu.

### Kamery UniFi Protect i pompa ciepła NIBE

Oba dodatki działają w sieci domowej, bez chmury i bez Home Assistant. Włączysz je w **Integracje**, a na pasku pojawią się nowe zakładki.

- **Kamery:** obraz na żywo ze wszystkich kamer z konsoli UniFi (UDM, UNVR, UNVR Instant, Cloud Key) i jedna kamera z bliska, bez dźwięku. Kamery są też w boksie na ekranie głównym (można je tam wyłączyć). Kamera z ekranu głównego, która wykryje ruch, powiększa się na 15 sekund, a o ruchu przed każdą kamerą przychodzi powiadomienie. Na żywo idzie do 6 kamer naraz, a gdy strumień się przerwie, widać zdjęcia. Panel sam włącza w konsoli strumień RTSPS. Potrzebny jest adres konsoli i klucz API z jej ustawień (Integrations).
- **Pompa ciepła:** temperatury, praca sprężarki i grzałki, alarmy, przesunięcie krzywej albo temperatura w domu, tryb i dogrzanie ciepłej wody. Potrzebna jest pompa z obsługą MODBUS40 i bramka ESP32 z [esphome-nibe](https://github.com/elupus/esphome-nibe).

W konfiguracji bramki dopisz adres tabletu do listy `source` i ustaw tabletowi stały adres w routerze:

```yaml
nibegw:
  udp:
    source:
      - 192.168.1.60   # tablet z Suplusem
  acknowledge:
    - MODBUS40
```

<table>
<tr><td><img src="docs/ekran-kamery.png" alt="Kamery UniFi Protect"></td><td><img src="docs/ekran-pompa.png" alt="Pompa ciepła NIBE"></td></tr>
</table>

### Wykresy

Przytrzymaj kafelek i wybierz **Wykres**. Zakresy: 24 godziny, 7, 30 i 90 dni oraz rok, a strzałki przechodzą do wcześniejszych okresów. Dane pochodzą z historii w SUPLA Cloud.

- **Zużycie liczników** w słupkach: co godzinę albo co dzień. Także z gniazdka z przypisanym licznikiem.
- **Energia pobrana i oddana** na jednym wykresie, dla domu z fotowoltaiką.
- **Fazy L1, L2 i L3** osobno albo razem.
- **Temperatura i wilgotność** jako linia, także z termometru przypisanego do termostatu.
- Dotknij wykresu albo przesuń po nim palcem, żeby odczytać dokładną wartość.

![Wykresy: energia pobrana i oddana oraz temperatura](grafiki/wykresy.png)

<table>
<tr><td><img src="docs/wykres-tydzien.png" alt="Zużycie z 7 dni"></td><td><img src="docs/wykres-miesiac.png" alt="Zużycie z 30 dni"></td></tr>
</table>

### Powiadomienia i ostrzeżenia

- **Dzwonek z historią** do 1000 wpisów, okienko na ekranie, dźwięk do wyboru i czytanie na głos.
- Od razu włączone są zalanie, zawory i słaba bateria. Bramy, okna, ruch, światła i inne rodzaje włączysz jednym dotknięciem, a dla temperatury i mocy ustawisz próg.
- **Ostrzeżenie o otwarciu:** okno na ekranie i sygnał co minutę, gdy brama lub okno są za długo otwarte. Z ciszą nocną.

Powiadomienia tworzy sam Suplus i tylko wtedy, gdy jest na ekranie. Powiadomienia ustawione w SUPLA Cloud na razie do niego nie przychodzą, więc zostaw je też w telefonie.

<table>
<tr><td><img src="docs/okienko-powiadomienia.png" alt="Nowe powiadomienie"></td><td><img src="docs/panel-historia.png" alt="Historia powiadomień"></td></tr>
</table>

### Głos

- Polecenia po polsku: po dotknięciu mikrofonu albo na komendę **„OK Supla”** (funkcja eksperymentalna).
- Przykłady: „zapal światło w salonie”, „zamknij wszystkie rolety”, „ustaw 21 stopni w sypialni”, „co jest otwarte”.
- Bramy, drzwi, zawory i sceny domyślnie pytają o potwierdzenie. Zmienisz to w Sterowanie → Potwierdzenia, a wyjątek ustawisz na każdym kafelku.
- Sceny i grupy też działają głosem: „uruchom scenę dobranoc”, „włącz grupę ogród”.
- **Panel sprawdza stan, zanim odpowie:** gdy roleta jest już otwarta, powie „już otwarta”, a nie „otwieram”.
- Gdy pasuje kilka kanałów, pyta „które?”, a Ty możesz odpowiedzieć głosem. Pytanie o bramę, drzwi albo zawór potwierdzasz tylko na ekranie.
- Panel może odpowiadać głosem, jeśli tablet ma polski głos, zwykle z usług Google.

### Panel ścienny

- **Wygaszacz:** zegar, zegar z pogodą albo z prognozą na 5 dni.
- **Przygaszanie** po ustawionym czasie, także do czarnego ekranu. Pierwszy dotyk tylko rozjaśnia ekran i niczego nie naciska.
- **Rozjaśnianie bez dotyku:** czujnikiem z SUPLA albo ruchem przed przednią kamerą tabletu.
- **Ochrona baterii tabletu** (funkcja eksperymentalna): ładowanie między wybranymi progami, przez gniazdko SUPLA, które umie wyłączyć się na czas.
- Pełny ekran, ekran stale włączony, start po włączeniu tabletu, powrót na ekran główny po wybranym czasie.
- Obsługa dotykiem, pilotem i klawiaturą. Układ poziomy, skaluje się do wielkości ekranu.

<table>
<tr><td><img src="docs/wygaszacz-prognoza.png" alt="Wygaszacz z prognozą"></td><td><img src="docs/glos-slucha.png" alt="Sterowanie głosem"></td></tr>
<tr><td><img src="docs/panel-ochrona-baterii.png" alt="Ochrona baterii tabletu"></td><td><img src="docs/panel-rozjasnianie.png" alt="Rozjaśnianie bez dotyku"></td></tr>
</table>

### Dopasowanie

- **Boksy na każdej karcie:** własne nazwy, wielkość, miejsce, kanały, sceny i grupy. Bez zmian karty układają się same.
- **Ikony kanałów** dobrane do rodzaju kanału albo własne z SUPLA Cloud oraz ikony i kolejność zakładek.
- **Kopia wyglądu** do pliku albo na drugie urządzenie: [jak to zrobić](#ten-sam-układ-na-kilku-urządzeniach).
- Lupka do szukania kanałów, scen i grup.
- Zakładki według rodzaju urządzeń albo według lokalizacji z SUPLA Cloud, np. Salon i Kuchnia.
- Ukrywanie wybranych kanałów oraz tych, które są offline.

<table>
<tr><td><img src="docs/ekran-lokalizacja.png" alt="Zakładki według lokalizacji"></td><td><img src="docs/karta-uklad.png" alt="Układanie boksów na karcie"></td></tr>
</table>

## Instalacja

1. Na tablecie pobierz [Suplus.apk](https://github.com/MatiSurex/Suplus/releases/latest/download/Suplus.apk). Ten link zawsze prowadzi do najnowszej podpisanej wersji.
2. Otwórz pobrany plik i zezwól na instalację z tego źródła. Play Protect może ostrzegać, bo aplikacja nie pochodzi ze Sklepu Play.

## Pierwsze uruchomienie

1. W SUPLA Cloud, w zakładce **Aplikacje**, włącz rejestrację aplikacji.
2. W Suplus wpisz e-mail konta. Serwer znajdzie się sam, możesz go też podać (np. `svr5.supla.org`). Hasło konta jest opcjonalne.
3. W SUPLA Cloud przypisz nowej aplikacji „Suplus …” identyfikator dostępu. Panel zobaczy kanały z lokalizacji tego identyfikatora.
4. Ustawienia są pod logo. W **Wygląd → Kanały** wybierz kanały, sceny i grupy na ekran główny oraz to, o czym panel ma ostrzegać i powiadamiać.
5. W **Wygląd → Pogoda** wybierz miasto, a w **Urządzenie → Ekran** wygaszacz i czas przygaszania.

Panel sam sprawdza, czy jest nowa wersja, ale instaluje ją dopiero po Twojej zgodzie. Po minucie w tle rozłącza się z SUPLA, więc ostrzeżenia działają tylko, gdy jest na ekranie.

## Ten sam układ na kilku urządzeniach

Ustawiasz jeden tablet, a potem przenosisz jego wygląd na następne, bez układania wszystkiego od nowa.

![Pierwszy tablet pokazuje kod, na drugim go wpisujesz](grafiki/synchronizacja.png)

1. Na obu urządzeniach zaloguj Suplusa do **tego samego konta SUPLA** i podłącz je do **tej samej sieci Wi-Fi**. Oba muszą mieć wersję 0.6.0 lub nowszą.
2. Na gotowym tablecie dotknij logo i otwórz **Wygląd → Boksy i kafelki → Kopia wyglądu → Wyślij**. Zobaczysz 9-cyfrowy kod.
3. Na drugim w tym samym miejscu wybierz **Odbierz** i wpisz kod.

Kod działa raz i tylko wtedy, gdy okno z nim jest otwarte. Dla kolejnego tabletu wyślij wygląd jeszcze raz.

| Przenosi się | Zostaje osobno na każdym urządzeniu |
|---|---|
| boksy i karty, kolejność i ukryte kanały | konto, hasła i adres serwera |
| ikony i kolejność zakładek | miasto do pogody |
| rodzaj bram, własne ikony, wartości i okresy na kafelkach | dźwięki, ostrzeżenia i powiadomienia |
| wygląd rolet i wygaszacz | potwierdzenia i ustawienia głosu |

- **To jednorazowa kopia, a nie stałe połączenie.** Późniejsza zmiana na jednym tablecie nie pojawi się sama na drugim, trzeba ją wysłać ponownie. Stale wspólne są tylko opłaty, przeglądy i wywóz śmieci, po połączeniu urządzeń w **Ustawienia → Urządzenie → Wspólne dane**.
- **Coś poszło nie tak?** Przycisk **Cofnij** w tym samym miejscu przywraca poprzedni układ.
- **Tablety są daleko od siebie albo w różnych sieciach?** Wybierz **Zapisz**, przenieś plik na drugie urządzenie i tam użyj **Wczytaj**.
- Drugi tablet pokaże tylko te kanały, które ma w swoim identyfikatorze dostępu.

<table>
<tr><td><img src="docs/panel-kopia.png" alt="Kopia wyglądu w ustawieniach"></td><td><img src="docs/kopia-pytanie.png" alt="Zapis kopii przed wysłaniem"></td></tr>
</table>

## Bezpieczeństwo

- Hasło konta nie jest zapisywane. Tablet pamięta tylko losowy klucz aplikacji, który możesz w każdej chwili zablokować w SUPLA Cloud.
- Certyfikat serwera jest sprawdzany. Serwer z własnym certyfikatem jest zapamiętywany przy pierwszym połączeniu, a późniejsza zmiana
  zatrzymuje połączenie do czasu potwierdzenia w **System → Konto SUPLA**.
- Hasło „OK Supla” rozpoznaje sam tablet i ten dźwięk go nie opuszcza. Polecenie, gdy widać „Słucham”, trafia do usługi rozpoznawania mowy tabletu, zwykle Google.
- Kamera jest domyślnie wyłączona. Po włączeniu działa tylko przy przygaszonym ekranie i 10 s przed przygaszeniem, żeby wykryć ruch. Obraz nie jest zapisywany ani wysyłany.
- Zużycie liczników, dane do wykresów i własne ikony panel pobiera z SUPLA Cloud, z dostępem do odczytu, o który prosi serwer SUPLA. Nie zapisuje go i nie potrzebuje do tego hasła konta.
- Kopia wyglądu nie zawiera konta, haseł ani adresu serwera. Na drugie urządzenie idzie bezpośrednio przez sieć domową, a kod działa raz.
- Klucz API konsoli UniFi i adres bramki pompy zostają na tablecie. Certyfikat konsoli jest zapamiętywany przy pierwszym połączeniu, a po jego zmianie klucz nie jest wysyłany, dopóki tego nie potwierdzisz.
- Bramka pompy nie ma hasła ani szyfrowania. Lista `source` w ESPHome decyduje, kto może nią sterować, więc nie zostawiaj jej pustej.
- Pogoda jest pobierana tylko po wybraniu miasta. Serwis Open-Meteo dostaje nazwę i położenie miasta, bez danych konta i kanałów.
- Ustawienia nie są chronione hasłem: kto ma dostęp do tabletu, może je zmienić.

## Źródła danych

[Weather data by Open-Meteo.com](https://open-meteo.com/) i nazwy miast z [GeoNames](https://www.geonames.org/), na licencji [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Budowanie

Android Studio (otwórz folder) albo `./gradlew :app:assembleProba`. Testy: `./gradlew test`.

- `core/` – protokół SUPLA i logika bez zależności od Androida
- `app/` – aplikacja (Jetpack Compose)
- zrzuty w `docs/` rysują testy, a Actions dopisuje je do repozytorium po każdej zmianie na `main`

### Wydanie nowej wersji

Zmień `wersja` w `app/build.gradle.kts` i dopisz sekcję `## <numer>` na górze `ZMIANY.md`. Po wysłaniu zmian na `main` GitHub sam zbuduje APK,
przetestuje go i opublikuje wydanie z opisem zmian i dopiskiem o wsparciu (`.github/wsparcie.md`).

Sekret `APK_KLUCZ` (keystore PKCS12 w base64) daje stały podpis i plik `Suplus.apk`. Hasło do niego to sekret `APK_KLUCZ_HASLO`;
bez niego używane jest to samo hasło co w SuplikWearOS, więc możesz użyć tego samego klucza. Bez sekretu wydanie
nie powstaje. Wersja do prób (`Suplus-test.apk`) jest tylko w Actions, na stronie uruchomienia. Zachowaj kopię klucza: bez niego nie da się wydać aktualizacji dla zainstalowanych aplikacji.

Aplikacja szuka nowych wersji w wydaniach tego repozytorium.

Baner odświeża `python3 narzedzia/baner.py`, animację z tego opisu `python3 narzedzia/pokaz.py`, a grafiki wykresów i synchronizacji `python3 narzedzia/grafiki.py`. Wszystkie korzystają ze zrzutów w `docs/`.

## Podziękowania

Za kod: [Goral64](https://github.com/Goral64) (ukrywanie kanałów offline, rozjaśnianie ekranu bez dotyku). Za testy i pomysły: osobom z [wątku na forum SUPLA](https://forum.supla.org/viewtopic.php?t=19324).

## Wesprzyj projekt

Suplus jest darmowy i rozwijam go po godzinach. Jeśli Ci się przydaje, możesz postawić mi kawę:

- [BuyCoffee](https://buycoffee.to/lector)
- [PayPal](https://www.paypal.com/paypalme/Lector)

Wpłata jest dobrowolna i niczego nie odblokowuje. Pomaga też zgłoszenie błędu albo gwiazdka na GitHubie. Dziękuję!

## Licencja

GPL-2.0 (plik [LICENSE](LICENSE)), jak biblioteki SUPLA. Czcionka Montserrat: OFL. Ikony Font Awesome Free: CC BY 4.0. Hasło „OK Supla”: sherpa-onnx i model gigaspeech KWS, Apache-2.0. Odczyt PDF: PdfBox-Android, Apache-2.0 (`licencje/`).
Suplus nie jest oficjalnym produktem SUPLA; nazwa SUPLA należy do jej właściciela.
