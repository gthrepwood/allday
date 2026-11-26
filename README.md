# TodoApp

Anyag 3 (Material You) teendőlista Androidra (Kotlin + Jetpack Compose).

## Funkciók
- Teendők hozzáadása, teljesítése (áthúzott szöveg), törlése (swipe).
- Azonnali helyi mentés Room adatbázisba (újraindítás után visszaáll).
- WebSocket szinkronizáció (OkHttp) a Beállításokban megadott hoston.
- Beállítások QR-ból: kamera + QR beolvasás, `wsUrl` és `auth token` beállítása.
- Mentés / Visszaállítás JSON fájlba (Storage Access Framework).
- Dinamikus színek (Android 12+), világos/sötét/rendszer téma.

## QR-kód formátum
A `Beállítások QR-ból` menüpont a kamera képéről beolvasott QR tartalmat dolgozza fel
(`TodoViewModel.applyQr`). A várt formátum egy JSON objektum:

```json
{ "wsUrl": "ws://192.168.1.10:8080", "token": "eyJhbGciOiJIUzI1NiJ9..." }
```

- `wsUrl` (szöveg) → WebSocket URL.
- `token` (szöveg, opcionális) → auth token.

Ha a beolvasott tartalom nem érvényes JSON, a teljes szöveg `wsUrl`-ként kerül
beállításra, a token üres marad.

A kapcsolódáskor (`WebSocketClient.connect`) a whitespace karakterek törlődnek, és
`http://` → `ws://`, `https://` → `wss://` alakra normalizálódik. A nem üres token
`Authorization: Bearer <token>` fejlécben kerül elküldésre.

## Build
```bash
./build.sh          # vagy: ./gradlew :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

## Minta QR / WebSocket JSON
Lásd a `samples/` mappát.