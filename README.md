# Plyn

Jedna appka pro NomSys a CAMS. **Tato verze pouze čte**, nic neobjednává.

- Přihlášení probíhá na originálních stránkách uvnitř appky. Heslo ani kód appka nečte.
- Přihlášení se po novém spuštění appky nepřenáší.
- Jména polí v odpovědích NomSys a CAMS nejsou ověřená na skutečném účtu.

## Instalace
V telefonu otevřít Releases, stáhnout `plyn.apk`, nainstalovat.

## Aktualizace
Stálý podpis vyžaduje secrets `PLYN_KEYSTORE_B64` a `PLYN_KEYSTORE_PASSWORD`
(soubor `podpis-secrets.txt`, do repozitáře nepatří). Bez nich vzniká zkušební APK
a před instalací další verze je nutné appku odinstalovat.
