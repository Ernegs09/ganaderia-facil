# Ganadería Fácil (Android Offline-First)

Aplicación Android nativa en **Kotlin + Jetpack Compose + Room + WorkManager**, diseñada para adultos mayores sin experiencia tecnológica que administran compra, venta y renta de ganado, con sincronización automática sin duplicados hacia **Google Sheets** y respaldo de fotos en **Google Drive**.

## Características principales

- **Pantalla principal minimalista:** únicamente 4 botones grandes de alto contraste (**Compra**, **Venta**, **Renta**, **Ganado / Información**), barra superior con indicador de sincronización (verde/ámbar), menú **`⋮`** (Modo manos ocupadas ON/OFF, Corregir último registro, Estado de sincronización y fotos) y **tarjeta de cierre del día**.
- **Compra por lote (persona/día):** múltiples animales, destino *A corral* o *Venta directa / Sin corral* (*En tránsito*), cálculo automático `Peso × Precio × 0.93` o modo *A bulto*, cámara directa (tenga o no arete), abonos, *Falta por pagar* y aviso de saldo acumulado previo.
- **Venta con rellenado rápido y mismo peso del día:** selector con búsqueda por arete/seña, filtro por corral o *En tránsito* y cuadrícula de fotos recientes; interruptor **"Mismo peso de compra"** activado por defecto para animales comprados hoy o en tránsito.
- **Renta:** selección de animal o alta rápida, lugar con autocompletado, precio de renta y opción **"Se vendió / se quebró en el evento"**.
- **Ganado / Información:** pestañas *En corral* (grupos editables + días en corral + cambio de corral), *Vendidos* (días en corral, diferencia de kilos o "A bulto", diferencia de dinero) y *Rentas*.
- **Modo manos ocupadas (desde `⋮`):** botones más grandes y mayor contraste, teclado numérico directo, bloqueo de doble envío y confirmaciones de seguridad.
- **Arquitectura offline-first:** Room/SQLite con IDs únicos (`ANM-xxx`, `OP-xxx`, `RNT-xxx`), cola con **prioridad 1 para texto** (upsert por ID en `Compras`, `Ventas`, `Rentas`, `Resumen_Ganado`) y **prioridad 2 para fotos** en Google Drive.

## Estructura del proyecto

- `app/` — Aplicación Android Kotlin + Jetpack Compose + Room + WorkManager + pruebas unitarias.
- `google-apps-script/Code.gs` — Receptor Google Apps Script para Google Sheets y Google Drive.
- `google-apps-script/README_APPS_SCRIPT.md` — Guía paso a paso de despliegue en Google Sheets.
- `docs/DATABASE_SCHEMA.md` — Esquema completo de la base local Room/SQLite.

## Compilar y ejecutar pruebas

```bash
gradle testDebugUnitTest
gradle assembleDebug
```
