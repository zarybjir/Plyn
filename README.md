# Plyn: dvě ukázkové appky (NomSys, CAMS)

Obě jsou **ukázka se smyšlenými daty**. Do NomSys ani CAMS se nepřipojují.

## Instalace
1. Settings → Secrets and variables → Actions: `PLYN_KEYSTORE_B64` a `PLYN_KEYSTORE_PASSWORD`
   (hodnoty jsou v souboru `podpis-secrets.txt`).
2. Actions → Build APK → Run workflow.
3. V telefonu (přihlášený do GitHubu v prohlížeči) otevřít Releases, stáhnout
   `nomsys.apk` a `cams.apk`, nainstalovat.

## Aktualizace
Po každé změně v `main` vznikne nové vydání. V appce dole „Otevřít nejnovější verzi“,
stáhnout APK a nainstalovat přes stávající. Číslo nainstalované verze je nad tlačítkem.

Soubor `podpis-secrets.txt` si uschovat a do repozitáře nenahrávat. Bez stejného
klíče nepůjde nová verze nainstalovat přes starou.

Úprava obsahu: `nomsys/src/main/assets/index.html`, `cams/src/main/assets/index.html`.
