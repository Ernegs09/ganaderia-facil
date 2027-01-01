/**
 * Ganadería Fácil - Receptor Google Apps Script (Google Sheets + Google Drive)
 *
 * Funcionalidades:
 * 1. Crea automáticamente las 4 pestañas: Compras, Ventas, Rentas y Resumen_Ganado.
 * 2. Realiza UPSERT idempotente por ID único (ID_Fila / ID_Renta / ID_Animal) con LockService
 *    para garantizar CERO filas duplicadas ante reintentos o "Corregir último registro".
 * 3. Recibe fotos en segundo plano (Base64 JPEG), las guarda/reemplaza en Google Drive dentro
 *    de la carpeta "GanaderiaFacil_Fotos" y actualiza automáticamente Foto_Drive_URL en Sheets.
 */

const DRIVE_FOLDER_NAME = 'GanaderiaFacil_Fotos';

const SHEET_SCHEMAS = {
  Compras: [
    'ID_Fila',
    'ID_Operacion',
    'Fecha',
    'Vendedor',
    'Destino',
    'Corral',
    'ID_Animal',
    'Sexo',
    'Arete',
    'Sena',
    'Modo_Precio',
    'Peso_Kg',
    'Precio_Kg',
    'Total_Animal',
    'Total_Operacion',
    'Abono_Hoy',
    'Falta_Pagar',
    'Foto_Drive_URL',
    'Actualizado'
  ],
  Ventas: [
    'ID_Fila',
    'ID_Operacion',
    'Fecha',
    'Comprador',
    'Tipo_Venta',
    'ID_Animal',
    'Sexo',
    'Arete',
    'Sena',
    'Mismo_Peso_Compra',
    'Modo_Precio',
    'Peso_Kg',
    'Precio_Kg',
    'Total_Animal',
    'Costo_Compra',
    'Dias_En_Corral',
    'Diferencia_Kg',
    'Diferencia_Dinero',
    'Total_Operacion',
    'Abono_Recibido',
    'Falta_Cobrar',
    'Actualizado'
  ],
  Rentas: [
    'ID_Renta',
    'Fecha',
    'ID_Animal',
    'Arete',
    'Sena',
    'Lugar_Renta',
    'Precio_Renta',
    'Vendido_En_Evento',
    'Precio_Venta_Evento',
    'Actualizado'
  ],
  Resumen_Ganado: [
    'ID_Animal',
    'Estado',
    'Corral',
    'Sexo',
    'Arete',
    'Sena',
    'Fecha_Compra',
    'Vendedor',
    'Modo_Compra',
    'Peso_Compra_Kg',
    'Costo_Compra',
    'Fecha_Venta',
    'Comprador_Evento',
    'Modo_Venta',
    'Peso_Venta_Kg',
    'Total_Venta',
    'Dias_En_Corral',
    'Diferencia_Kg',
    'Diferencia_Dinero',
    'Foto_Drive_URL',
    'Actualizado'
  ]
};

/**
 * Ejecuta esta función una vez desde el editor de Apps Script para crear y dar formato a las hojas.
 */
function inicializarHojas() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  Object.keys(SHEET_SCHEMAS).forEach(function (sheetName) {
    ensureSheetWithHeaders_(ss, sheetName, SHEET_SCHEMAS[sheetName]);
  });
  getOrCreatePhotoFolder_();
  return 'Hojas y carpeta de Drive inicializadas correctamente.';
}

/**
 * Healthcheck GET para probar que la Web App está desplegada.
 */
function doGet() {
  return jsonResponse_({
    ok: true,
    app: 'Ganadería Fácil',
    sheets: Object.keys(SHEET_SCHEMAS)
  });
}

/**
 * Punto de entrada principal para la app Android offline-first.
 */
function doPost(e) {
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(25000);

    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse_({ ok: false, error: 'Solicitud vacía' });
    }

    const body = JSON.parse(e.postData.contents);

    // Validación opcional de secreto compartido (Propiedades del script -> API_SECRET)
    const configuredSecret = PropertiesService.getScriptProperties().getProperty('API_SECRET') || '';
    if (configuredSecret && body.secret !== configuredSecret) {
      return jsonResponse_({ ok: false, error: 'Clave API_SECRET inválida' });
    }

    if (body.action === 'upsert_batch') {
      return handleUpsertBatch_(body.rows || []);
    }

    if (body.action === 'upload_photo') {
      return handleUploadPhoto_(body);
    }

    return jsonResponse_({ ok: false, error: 'Acción no reconocida: ' + body.action });
  } catch (err) {
    return jsonResponse_({ ok: false, error: String(err && err.message ? err.message : err) });
  } finally {
    try {
      lock.releaseLock();
    } catch (_) {}
  }
}

/**
 * Procesa un lote de filas de texto (Compras, Ventas, Rentas, Resumen_Ganado)
 * haciendo upsert por ID sin duplicar registros.
 */
function handleUpsertBatch_(rows) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let upsertedCount = 0;

  rows.forEach(function (rowObj) {
    const sheetName = rowObj.sheet;
    const headers = SHEET_SCHEMAS[sheetName];
    if (!headers) {
      throw new Error('Pestaña desconocida: ' + sheetName);
    }

    const sheet = ensureSheetWithHeaders_(ss, sheetName, headers);
    const idColumnName = rowObj.id_column || headers[0];
    const idColIndex = headers.indexOf(idColumnName);
    if (idColIndex < 0) {
      throw new Error('Columna ID inválida (' + idColumnName + ') en ' + sheetName);
    }

    const recordId = String(rowObj.record_id || (rowObj.data && rowObj.data[idColumnName]) || '').trim();
    if (!recordId) {
      throw new Error('Falta record_id para upsert en ' + sheetName);
    }

    const data = rowObj.data || {};
    const rowValues = headers.map(function (col) {
      const val = data[col];
      return val === undefined || val === null ? '' : val;
    });

    const existingRowNumber = findRowById_(sheet, idColIndex + 1, recordId);

    if (existingRowNumber > 0) {
      // Conservar Foto_Drive_URL existente si el nuevo envío viene vacío
      const photoColIdx = headers.indexOf('Foto_Drive_URL');
      if (photoColIdx >= 0 && !rowValues[photoColIdx]) {
        const currentUrl = sheet.getRange(existingRowNumber, photoColIdx + 1).getValue();
        if (currentUrl) {
          rowValues[photoColIdx] = currentUrl;
        }
      }
      sheet.getRange(existingRowNumber, 1, 1, headers.length).setValues([rowValues]);
    } else {
      sheet.appendRow(rowValues);
    }
    upsertedCount++;
  });

  SpreadsheetApp.flush();
  return jsonResponse_({ ok: true, upserted: upsertedCount });
}

/**
 * Recibe una foto en Base64, la guarda/reemplaza en Google Drive y actualiza
 * el enlace en Resumen_Ganado y Compras para ese ID_Animal.
 */
function handleUploadPhoto_(body) {
  const animalId = String(body.animal_id || '').trim();
  const base64Data = String(body.base64_data || '').trim();
  const fileName = String(body.file_name || (animalId + '.jpg')).trim();
  const mimeType = String(body.mime_type || 'image/jpeg');

  if (!animalId || !base64Data) {
    return jsonResponse_({ ok: false, error: 'Falta animal_id o base64_data' });
  }

  const folder = getOrCreatePhotoFolder_();

  // Reemplazar si ya existía una foto con el mismo nombre (sin duplicar archivos en Drive)
  const existingFiles = folder.getFilesByName(fileName);
  while (existingFiles.hasNext()) {
    existingFiles.next().setTrashed(true);
  }

  const bytes = Utilities.base64Decode(base64Data);
  const blob = Utilities.newBlob(bytes, mimeType, fileName);
  const file = folder.createFile(blob);
  const driveUrl = file.getUrl();

  // Actualizar Foto_Drive_URL en Resumen_Ganado y Compras
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  updatePhotoUrlInSheet_(ss, 'Resumen_Ganado', 'ID_Animal', animalId, driveUrl);
  updatePhotoUrlInSheet_(ss, 'Compras', 'ID_Animal', animalId, driveUrl);
  SpreadsheetApp.flush();

  return jsonResponse_({
    ok: true,
    file_id: file.getId(),
    drive_url: driveUrl
  });
}

function updatePhotoUrlInSheet_(ss, sheetName, animalIdColName, animalId, driveUrl) {
  const headers = SHEET_SCHEMAS[sheetName];
  if (!headers) return;
  const sheet = ss.getSheetByName(sheetName);
  if (!sheet || sheet.getLastRow() < 2) return;

  const idCol = headers.indexOf(animalIdColName) + 1;
  const photoCol = headers.indexOf('Foto_Drive_URL') + 1;
  if (idCol <= 0 || photoCol <= 0) return;

  const values = sheet.getRange(2, idCol, sheet.getLastRow() - 1, 1).getValues();
  for (let i = 0; i < values.length; i++) {
    if (String(values[i][0]).trim() === animalId) {
      sheet.getRange(i + 2, photoCol).setValue(driveUrl);
    }
  }
}

function ensureSheetWithHeaders_(ss, sheetName, headers) {
  let sheet = ss.getSheetByName(sheetName);
  if (!sheet) {
    sheet = ss.insertSheet(sheetName);
  }
  if (sheet.getLastRow() === 0) {
    const headerRange = sheet.getRange(1, 1, 1, headers.length);
    headerRange.setValues([headers]);
    headerRange.setFontWeight('bold');
    headerRange.setBackground('#14532D');
    headerRange.setFontColor('#FFFFFF');
    sheet.setFrozenRows(1);
  }
  return sheet;
}

function findRowById_(sheet, idColumnNumber, recordId) {
  const lastRow = sheet.getLastRow();
  if (lastRow < 2) return -1;
  const ids = sheet.getRange(2, idColumnNumber, lastRow - 1, 1).getValues();
  for (let i = 0; i < ids.length; i++) {
    if (String(ids[i][0]).trim() === recordId) {
      return i + 2;
    }
  }
  return -1;
}

function getOrCreatePhotoFolder_() {
  const folders = DriveApp.getFoldersByName(DRIVE_FOLDER_NAME);
  if (folders.hasNext()) {
    return folders.next();
  }
  return DriveApp.createFolder(DRIVE_FOLDER_NAME);
}

function jsonResponse_(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
