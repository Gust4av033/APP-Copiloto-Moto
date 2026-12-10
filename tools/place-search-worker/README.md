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

## 3. Presupuesto diario antes de publicar

El límite de `30` solicitudes por `60 s` e IP (`RATE_LIMIT_MAX_REQUESTS` /
`RATE_LIMIT_WINDOW_SECONDS`) usa un `Map` en memoria del módulo. Es únicamente
un freno best-effort por isolate: se reinicia al reciclarlo, mantiene como
máximo 2,048 claves y no suma procesos, isolates ni direcciones IP. **No es un
tope global de gasto.** La regla de Rate Limiting de WAF también limita
solicitudes, no sustituye un presupuesto global de llamadas al proveedor.

El Worker incorpora un presupuesto compartido mediante un Durable Object
singleton con almacenamiento SQLite. La lectura de caché de respuestas `200`
de 6 horas (`CACHE_TTL_SECONDS = 21600`) ocurre primero; un acierto no consulta
ni incrementa el Durable Object. Cada falta de caché pasa por el contador
compartido antes de intentar una llamada real a Geoapify. El contador diario es
UTC, se limita a **2,700 intentos por día** (margen bajo los 3,000 créditos/día
del [plan gratuito de Geoapify](https://www.geoapify.com/pricing/); su tarifa
indica que una consulta sencilla suele consumir un crédito) y se comparte entre las
solicitudes que llegan a este Worker desde cualquier IP/isolate. Cada intento
hacia Geoapify consume presupuesto incluso si la respuesta upstream falla, para
no permitir reintentos ilimitados tras errores.

La documentación vigente de Cloudflare indica que Durable Objects SQLite están
disponibles en Workers Free, con 100,000 solicitudes de DO/día, 100,000 filas
escritas/día y 5 millones de filas leídas/día; el contador usa una solicitud,
lectura y escritura por falta de caché. Los límites gratuitos se reinician a
las 00:00 UTC. Referencia: [precios de Durable Objects](https://developers.cloudflare.com/durable-objects/platform/pricing/).

Al alcanzar el presupuesto, `/search` responde HTTP `429`, cuerpo
`{"error":"daily_budget_exhausted"}` y `Retry-After` hasta las 00:00 UTC. APP
muestra un aviso explícito y permite cerrar la hoja para mantener presionado un
punto del mapa; no cambia de proveedor ni inventa resultados. Si falta el
binding o el Durable Object falla, el Worker falla cerrado con HTTP `503` y no
llama a Geoapify. La protección cubre este Worker y su cuenta de proveedor; un
segundo Worker que comparta la misma clave necesitaría usar el mismo Durable
Object/namespace para compartir el presupuesto.

El binding y la migración SQLite están declarados en `wrangler.toml`, pero no
se crea ni despliega ningún recurso desde este cambio local. Antes de publicar,
confirmá el plan vigente de Geoapify, la clave/secreto del Worker, la migración
del Durable Object y la cuota en métricas. Nunca configures la clave en Android,
Git ni logs. El contador limita las llamadas salientes de este Worker, no el
consumo de la misma clave desde otros proyectos/APIs; dedicá una clave al
Worker y revisá el panel de uso. Geoapify describe su cupo gratuito como soft,
no como un corte automático garantizado al alcanzar 3,000 créditos.

## 4. Desplegar cuando esté aprobado

```powershell
cd tools/place-search-worker
npx wrangler secret put GEOAPIFY_API_KEY
npx wrangler deploy
```

La URL base compilada por defecto para las variantes normales es
`https://app-copiloto-place-search.copiloto-moto-sv.workers.dev` (sin `/search`).
Puede sustituirse para una compilación normal con la propiedad Gradle
`-PplaceSearchWorkerUrl=https://...`; nunca contiene la clave de Geoapify. Full
y Playstore usan `GEOAPIFY_WORKER` sin exponer editor ni selector técnico.
FieldTest conserva URL editable, selección manual y modo en vivo para pruebas.
En ambas variantes, una instalación anterior necesita autorizar explícitamente
Geoapify; el consentimiento viejo de Nominatim u otro endpoint no se migra.
