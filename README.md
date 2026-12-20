# Kadiaľ – MHD Bratislava

Jednoduchý vyhľadávač spojení bratislavskej MHD do mobilu. Namiesto jednej trasy ponúkne viac možností naraz: najrýchlejšiu, s najmenej prestupmi, s najmenej chôdzou aj „prekvapivú“ s viac chôdzou. Pri prestupe ukáže, či ho stihneš, a pri pešej trase aj stúpanie.

Appka je jedna statická stránka (`index.html`). Beží na GitHub Pages, bez servera a bez prihlásenia. Nastavenia sa ukladajú len v tvojom prehliadači.

## Ako ju otvoriť

1. V repozitári: **Settings → Pages → Build and deployment → Source: Deploy from a branch**, vetva `main`, priečinok `/ (root)`.
2. Po minúte beží na `https://ivandrgi.github.io/Kadial/`.
3. V mobile: otvor adresu a zvoľ **Pridať na plochu** (Android: menu Chrome, iPhone: Zdieľať v Safari). Appka sa potom otvára ako samostatná aplikácia.

## Android appka

Rovnaká appka ako APK do telefónu, navyše s pripomienkami: na detaile cesty ťukni **„Upozorni ma: kedy vyraziť a kedy overiť meškanie“**. Asi 15 minút pred nástupom (a pri prestupe, keď už sedíš v predošlom spoji) príde upozornenie a ťuknutím sa otvorí oficiálna zastávková tabuľa DPB alebo kdejemhd priamo v appke. Cestovné poriadky si appka pri štarte stiahne čerstvé z tohto repozitára.

1. Jednorazovo: **Settings → Secrets and variables → Actions → New repository secret**, názov `KEYSTORE_PASSWORD`, hodnota = dlhé heslo, ktoré si niekde poznač. Ním sa šifruje podpisový kľúč appky (bez neho by nová verzia nešla nainštalovať cez starú).
2. **Actions → Zostaviť Android appku → Run workflow** (ďalej sa zostaví sama pri každej zmene appky).
3. V mobile otvor **Releases**, stiahni `kadial.apk`, otvor ho a povoľ inštaláciu z tohto zdroja.

## Cestovné poriadky sa obnovujú samy

Súbor `.github/workflows/gtfs.yml` každú noc (02:17 UTC) stiahne oficiálne cestovné poriadky DPB vo formáte GTFS a pomocou `tools/build_data.py` z nich zostaví `data.json`. Nový súbor uloží do repozitára len vtedy, keď sa poriadky naozaj zmenili. Obnovu spustíš aj ručne: **Actions → Obnoviť cestovné poriadky DPB → Run workflow**.

Ak by workflow nemal právo zapisovať: **Settings → Actions → General → Workflow permissions → Read and write permissions**.

## Polohy a meškania vozidiel

Skutočné polohy vozidiel DPB dnes nikto nezverejňuje ako otvorené dáta. Meškania v appke sú preto zatiaľ **simulované** a appka to pri nich vždy píše. Skutočné meškania otvoríš tlačidlom **„Tabuľa DPB naživo“** (oficiálna zastávková tabuľa DPB a imhd.sk) alebo **„Skutočné meškania naživo“** (nezávislý web kdejemhd.sk, údaje DPB). Na detaile cesty sa tlačidlo **„Over linku … naživo“** objaví 20 minút pred odchodom. Appka z tabúl nič nečíta, len ich otvorí.

## Zdroje a licencie

- **Cestovné poriadky:** Dopravný podnik Bratislava, a. s., GTFS, licencia CC BY 4.0. Zdroj údajov: Mesto Bratislava – https://data.bratislava.sk
- **Výšky terénu:** SRTM v4.1, CGIAR-CSI (z dát NASA/USGS), mriežka asi 90 m. Jarvis A., H. I. Reuter, A. Nelson, E. Guevara (2008): Hole-filled SRTM for the globe Version 4, CGIAR-CSI SRTM 90m Database, https://srtm.csi.cgiar.org
- **Živé tabule (odkazy):** imhd.sk a DPB (online zastávková tabuľa); kdejemhd.sk, nezávislý projekt, údaje DPB.

Appka nie je oficiálnou službou DPB ani mesta. Údaje majú informatívny charakter.
