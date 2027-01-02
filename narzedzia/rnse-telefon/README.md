# Emulator RNS-E na telefon

Strona, która uruchamia oprogramowanie radia RNS-E w przeglądarce telefonu. Emulator to
[jroark/rnse](https://github.com/jroark/rnse) (John Roark, MIT, `LICENSE-rnse`) skompilowany do WebAssembly,
commit `b80d6fd` z poprawką `rnse.patch` (jazda i zmiana pozycji w trakcie działania oraz adres kodowania auta w nowszych wersjach, np. VB48 0793: `0xb8002c48`).

Oprogramowania radia tu nie ma i nie wolno go tu dodawać: użytkownik wybiera własny plik `.iso` albo `.zip`.

| Plik | Co to |
|---|---|
| `index.html`, `worker.js` | strona i wątek emulatora |
| `rnse.wasm` | skompilowany emulator |
| `frazy.json` | teksty polskich komunikatów (z `osm2rnse-pl`) |
| `mapa_lodz.json` | nie ma w repozytorium: początek płyty ISO (base64) ze zmyśloną mapą Łodzi i polskim głosem |

## Budowanie

```sh
git clone https://github.com/jroark/rnse && cd rnse && git checkout b80d6fd
git apply .../narzedzia/rnse-telefon/rnse.patch
rustup target add wasm32-unknown-unknown
cargo build --release --lib --target wasm32-unknown-unknown \
  --config 'profile.release.debug=0' --config 'profile.release.strip=true'
cp target/wasm32-unknown-unknown/release/rnse.wasm .../narzedzia/rnse-telefon/
```

Uruchomienie u siebie: `python3 -m http.server` w tym katalogu. Bez `mapa_lodz.json` wybierz własną płytę z mapą.

## Ograniczenia

- Emulator nie odtwarza głosu nawigacji podczas jazdy. Zakładka „Głos” odtwarza nagrania prosto z płyty.
- Sterowania głosem (SDS) nie da się tu sprawdzić.
- Dobry wynik tutaj nie jest dowodem, że coś zadziała w prawdziwym radiu.

## Polskie menu

Strona przyjmuje paczkę językową pcbbc (`LanguagePack_pl.zip` z <https://rnse.pcbbc.co.uk/lang-pack.php>; nie ma jej w repozytorium).
Wpisuje ją tam, gdzie robi to radio (`0x01b20000`, 128 KB; w pliku drugi blok, `V574`), i po starcie wybiera język w SETUP.
Działa dla europejskich 193 z oprogramowaniem od 0300. Procedura instalacji z karty SD została sprawdzona osobno:
w kopii testowej oprogramowania zmieniono tylko slot karty, bo emulator nie obsługuje slotu SD1.

Poprawka w `rnse.patch`: usługa 6 zastępczego boot ROM-u dla 193 zwraca 0 zamiast 9. Przy 9 radio czyści pamięć i gubi znacznik wgranego języka.
Wartość 0 zmierzono tylko na 192; dla 193 to założenie.
