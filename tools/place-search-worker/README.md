# Worker de búsqueda de lugares (Cloudflare + Geoapify)

Piloto mínimo de autocompletado para **APP Copiloto Moto**. Expone `GET /search?q=...` en formato compatible con el parser actual (`jsonv2`), consultando **Geoapify Address Autocomplete** con `lang=es` y `filter=countrycode:sv`, sin recibir ni enviar GPS del teléfono.

## 1. Configurar el secreto local (sin subirlo a Git)

1. Copiá `.dev.vars.example` como `.dev.vars` (ya está ignorado por `.gitignore`):
   ```powershell
   Copy-Item tools/place-search-worker/.dev.vars.example tools/place-search-worker/.dev.vars
   ```
2. Pegá tu clave gratuita de Geoapify dentro de `tools/place-search-worker/.dev.vars`:
   ```dotenv
   GEOAPIFY_API_KEY=tu_clave_real_de_geoapify
   ```

## 2. Probar en local (por separado de Android)

> **Importante:** la app Android exige HTTPS en puerto `443` y sin redirecciones; **no** modifiques Android para apuntar a `http://127.0.0.1:8787`. Probá el Worker en tu PC con Node/Wrangler y `curl`.

```powershell
cd tools/place-search-worker
npm test
npx wrangler dev
```

Con `wrangler dev` corriendo en local (`127.0.0.1:8787`):

```powershell
curl "http://127.0.0.1:8787/search?q=Universidad%20de%20El%20Salva"
curl "http://127.0.0.1:8787/search?q=Walmart%20Santa%20Ele"
curl "http://127.0.0.1:8787/search?q=SIST%20Soporte%20y%20Suministro%20Inform%C3%A1tico"
```

## 3. Controles de cuota obligatorios antes de exponer el endpoint

Este Worker incluye un límite deslizante por instancia (`RATE_LIMIT_MAX_REQUESTS = 30` por `60 s` por IP) y caché de `6 h` (`CACHE_TTL_SECONDS = 21600`) solo para respuestas `200`. Antes de usarlo en producción o abrir la URL `*.workers.dev`:

1. **Regla Rate Limiting en Cloudflare WAF** (por ejemplo, máximo `30 req/min` por IP en la ruta `/search`) para frenar abuso distribuido entre múltiples isolates.
2. **Alerta / tope de créditos en Geoapify** (el plan gratuito ofrece `3,000` créditos/día).
3. **Opcional en producción:** restringir el acceso por cabecera `User-Agent` esperada (`APP-Copiloto-Moto/...`) en una regla WAF de Cloudflare si querés bloquear tráfico de navegadores genéricos.

## 4. Desplegar cuando esté aprobado

```powershell
cd tools/place-search-worker
npx wrangler secret put GEOAPIFY_API_KEY
npx wrangler deploy
```

Luego en la app Android (hoja **Buscar destino** → **Autorizar búsqueda en Internet**):
1. Pegá la URL HTTPS desplegada (`https://app-copiloto-place-search.<tu-subdominio>.workers.dev`).
2. Seleccioná **Worker Geoapify (en vivo)**.
3. Activá el consentimiento y guardá.
