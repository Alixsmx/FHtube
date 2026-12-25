# Serwer imprezy FHTube

Mały serwer na Cloudflare Workers (darmowe konto wystarczy), przez który telefony znajomych wiedzą, co gra i w którym miejscu. Filmy każdy telefon bierze sam z YouTube.

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/Alixsmx/FHtube/tree/main/party-relay)

Po wdrożeniu Cloudflare pokaże adres kończący się na `.workers.dev`. Trafia on do `RELAY` w `mobile/src/stmobile/java/com/newtube/mobile/ui/party/Party.java`. Dopóki jest pusty, aplikacja nie pokazuje Imprezy.
