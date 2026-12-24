# Plyn: dvě ukázkové appky (NomSys, CAMS)

Obě jsou **ukázka se smyšlenými daty**. Do NomSys ani CAMS se nepřipojují.

## Nahrání
1. Obsah této složky nahrát do **veřejného** repozitáře, větev `main`, včetně složky `.github`.
   (Aktualizace v appce čte vydání bez přihlášení, u soukromého repa nefunguje.)
2. Settings → Secrets and variables → Actions → přidat `PLYN_KEYSTORE_B64`
   a `PLYN_KEYSTORE_PASSWORD` (hodnoty jsou v souboru `podpis-secrets.txt`).
3. Actions → Build APK → Run workflow.
4. V telefonu otevřít Releases, stáhnout `nomsys.apk` a `cams.apk`, nainstalovat.

## Aktualizace
Po každé změně v `main` vznikne nové vydání. V appce dole: „Zkontrolovat aktualizaci“.
Soubor `podpis-secrets.txt` si uschovat a do repozitáře nenahrávat. Bez stejného
klíče nepůjde nová verze nainstalovat přes starou.

Úprava obsahu: `nomsys/src/main/assets/index.html`, `cams/src/main/assets/index.html`.
