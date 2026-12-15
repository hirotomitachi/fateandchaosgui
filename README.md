# Fate & Chaos: GUI (Forge 1.20.1)

GUI kupców (Wytwórz / Kup / Napraw), własny system pieniędzy i konfigurowalni kupcy.

## Budowanie

Wymagany Java 17 (JDK).

```
./gradlew build          # Windows: gradlew.bat build
```

Gotowy mod: `build/libs/fatechaosgui-1.1.2.jar` → wrzuć do `mods/` (klient i serwer).
Do testów w IDE: `./gradlew genIntellijRuns` (lub `genEclipseRuns`), potem `runClient`.
Jeśli Forge 47.3.0 nie jest dostępny, zmień `forge_version` w `gradle.properties` na nowszy z linii 1.20.1 (47.x).

## Komendy

| Komenda | Kto | Opis |
|---|---|---|
| `/fc gui <gracz> <kupiec>` | op | otwiera GUI kupca danemu graczowi (np. `/fc gui Steve John`) |
| `/fc money` | każdy | własne saldo |
| `/fc money <gracz>` | op | saldo gracza |
| `/fc money <gracz> add/remove/set <kwota>` | op | zmiana salda (kwota np. `12.50`) |
| `/fc reload` | op | przeładowanie configu bez restartu (wypisuje błędy w wpisach) |

Pieniądze: per gracz, zapisywane w świecie (overworld), start od 0, **nie giną przy śmierci**. Przechowywane w groszach.

## Config (`config/fatechaosgui/`)

Oba pliki powstają automatycznie przy pierwszym starcie serwera z przykładami.

### `merchants.json`
Klucz = nazwa kupca użyta w komendzie (wielkość liter bez znaczenia).

```json
"John": {
  "displayName": "John",
  "type": "BLACKSMITH",        // BLACKSMITH (kowal) | ARMORSMITH (płatnerz)
  "tier": 2,                   // 1 Rzemieślnik, 2 Mistrz, 3 Arcymistrz
  "repairEnabled": true,
  "craft": [{
    "result": { "item": "minecraft:iron_sword", "count": 1, "nbt": "{...}" },
    "ingredients": [ { "tag": "forge:ingots/iron", "count": 2 }, { "item": "minecraft:stick", "count": 1 } ],
    "schematicTag": "iron_sword",   // gracz musi mieć ten tag (/tag <gracz> add iron_sword); pomiń = bez schematu
    "price": 15.0,
    "minTier": 1                    // za niski stopień kupca = pozycja widoczna, ale zablokowana (czerwony ✕)
  }],
  "buy": [{
    "item": "minecraft:iron_ingot", "count": 1, "price": 1.0, "minTier": 1,
    "packs": [1, 2, 4, 8]           // opcjonalnie, domyślnie z settings.json
  }]
}
```
Przedmioty z innych modów: po prostu ich id (`modid:item`). Wpisy z nieistniejącym przedmiotem są pomijane i zgłaszane w logu / po `/fc reload`.
Schemat nadajesz graczowi komendą vanilla `/tag <gracz> add <tag>`.

### `settings.json`
- `tiers` – nazwa i **mnożnik ceny** każdego stopnia (domyślnie 1: ×1.2, 2: ×1.0, 3: ×0.9). Działa na wytwarzanie, kupowanie i naprawę.
- `repair` – wzór ceny naprawy:
  `basePrice × (zużycie ^ damageExponent) × (1 + poziomGracza × perPlayerLevelBonus) × [wrongTypeMultiplier] × mnożnikStopnia`, nie mniej niż `minPrice`.
  Kowal naprawiający zbroję i płatnerz naprawiający nie-zbroję płacą `wrongTypeMultiplier` (domyślnie ×2).
  `blacklist` – przedmioty niemożliwe do naprawy.
- `currencySymbol`, `defaultBuyPacks`.
- `playerLevelSource` – `FATE_AND_CHAOS` (domyślnie; poziom z moda fate_and_chaos) albo `NONE` (poziom nie wpływa na cenę). Vanilla XP nie jest używany; stara wartość `VANILLA_XP` działa jak `FATE_AND_CHAOS`.

### Tekstury GUI (resourcepack)
Każdy element okna ma własny plik PNG w `assets/fatechaosgui/textures/gui/` - w resourcepacku podmieniasz tylko te, które chcesz.
Tekstura jest rozciągana na cały element, więc może być w dowolnej rozdzielczości (np. 2x / 4x większa) - ważne, by miała te same
proporcje co domyślna. Elementy nie muszą być kwadratowe. Ikony ✓ i ✕ są rysowane 1:1.
`background.png` to uniwersalne tło całego okna; `background_craft/buy/repair.png` to nakładki rysowane na wierzchu tylko na danej zakładce
(domyślnie przezroczyste). Dla ostrych pikseli przy powiększeniu nie dodawaj nic; dla gładkiego skalowania dodaj do pliku `.png.mcmeta` z `{"texture":{"blur":true}}`.
Kolory tekstu nie są w teksturach (są w kodzie). Pasek wytrzymałości ma teksturę ramki, a jego wypełnienie ma dynamiczny kolor.

| Plik | Domyślny rozmiar (px) |
|---|---|
| `background.png` | 352x196 |
| `background_craft.png` | 352x196 |
| `background_buy.png` | 352x196 |
| `background_repair.png` | 352x196 |
| `header_name.png` | 112x14 |
| `header_type.png` | 112x14 |
| `header_tier.png` | 112x14 |
| `tab_craft_idle.png` | 112x18 |
| `tab_craft_hover.png` | 112x18 |
| `tab_craft_active.png` | 112x18 |
| `tab_buy_idle.png` | 112x18 |
| `tab_buy_hover.png` | 112x18 |
| `tab_buy_active.png` | 112x18 |
| `tab_repair_idle.png` | 112x18 |
| `tab_repair_hover.png` | 112x18 |
| `tab_repair_active.png` | 112x18 |
| `list_bg.png` | 112x140 |
| `row_idle.png` | 110x20 |
| `row_hover.png` | 110x20 |
| `row_selected.png` | 110x20 |
| `req_bg.png` | 118x90 |
| `preview_craft.png` | 62x62 |
| `preview_buy.png` | 52x52 |
| `preview_repair.png` | 62x62 |
| `qty_idle.png` | 28x16 |
| `qty_hover.png` | 28x16 |
| `qty_active.png` | 28x16 |
| `pay_enabled.png` | 92x18 |
| `pay_hover.png` | 92x18 |
| `pay_disabled.png` | 92x18 |
| `scroll_track.png` | 6x140 |
| `scroll_thumb.png` | 6x24 |
| `bar_frame.png` | 122x8 |
| `toast.png` | 120x14 |
| `icon_check.png` | 14x12 |
| `icon_cross.png` | 10x10 |

## Zachowanie GUI
- Każdy gracz ma własne okno; dane (ekwipunek, saldo, składniki) pobierane od serwera **przy każdym wejściu w zakładkę** i po każdej transakcji.
- Przy otwarciu zakładki zaznaczona jest pierwsza pozycja (w „Kup” – najmniejsza ilość).
- Lista przewijana kółkiem myszy, paskiem lub strzałkami ↑/↓ tylko gdy pozycje się nie mieszczą.
- Cena nad „Zapłać”: zielona = stać gracza, czerwona = nie stać.
- Wszystkie ceny i transakcje liczy serwer; klient niczego nie rozstrzyga.
- Wytwarzanie / kupno: najpierw pieniądze, potem składniki, potem przedmiot (przy braku miejsca w ekwipunku transakcja jest odrzucana przed pobraniem pieniędzy). Schemat (tag) się nie zużywa.
- Naprawa: ten jeden przedmiot, w tym samym slocie, do pełnej wytrzymałości; NBT i zaklęcia zostają.
- Po każdej transakcji serwer wysyła klientowi cały ekwipunek (w tym założoną zbroję), więc zmiany widać od razu.
- Nazwy, które nie mieszczą się w polu, przewijają się (marquee).
- Dopłata za kupca innego typu: czerwone „x2” obok ceny, po najechaniu pojawia się wyjaśnienie.
- `/fc gui` loguje otwarcie GUI tylko w konsoli serwera.

## Budowanie bez instalowania czegokolwiek (GitHub Actions)
Wrzuć zawartość tego folderu do nowego repozytorium na GitHubie (zakładka Actions → „Build mod” → Run workflow).
Po ok. 3-5 minutach gotowy `.jar` pobierzesz z sekcji „Artifacts” (`fatechaosgui-jar`).
