# Configuración de Google Sheets + Google Drive (Apps Script)

Sigue estos pasos una sola vez (puede hacerlo un familiar en 5 minutos):

1. Crea una hoja de cálculo nueva en Google Sheets llamada **Ganadería Fácil**.
2. En el menú superior abre **Extensiones → Apps Script**.
3. Borra el contenido inicial y pega completo el código del archivo [`Code.gs`](Code.gs).
4. Haz clic en **Guardar** (ícono de disquete).
5. En el selector de funciones arriba, elige `inicializarHojas` y pulsa **Ejecutar**.
   - Acepta los permisos de Google Sheets y Google Drive.
   - Esto crea automáticamente las 4 pestañas (`Compras`, `Ventas`, `Rentas`, `Resumen_Ganado`) y la carpeta `GanaderiaFacil_Fotos` en Google Drive.
6. *(Opcional recomendado)* Ve a **Configuración del proyecto → Propiedades de la secuencia de comandos** y agrega una propiedad llamada `API_SECRET` con una contraseña corta (ej. `rancho2027`).
7. Pulsa **Implementar → Nueva implementación**:
   - Tipo: **Aplicación web**
   - Ejecutar como: **Yo**
   - Quién tiene acceso: **Cualquier persona** (protegido con tu `API_SECRET` opcional)
   - Copia la **URL de la aplicación web** (`https://script.google.com/macros/s/.../exec`).
8. Abre la app **Ganadería Fácil** en el teléfono Android:
   - Toca el menú **`⋮`** → **Estado de sincronización y fotos**.
   - Pega la URL (y la clave `API_SECRET` si la configuraste) y pulsa **Guardar conexión**.

A partir de ese momento:
- Todos los registros se guardan primero en el teléfono (funciona 100% sin señal).
- Al recuperar señal, sube **primero los datos de texto** mediante *upsert* por ID (sin duplicados) y **después las fotos** a Google Drive en segundo plano.
