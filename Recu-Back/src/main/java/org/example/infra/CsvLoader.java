package org.example.infra;

import com.opencsv.CSVReader;
import jakarta.persistence.EntityManager;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Loader que se encarga únicamente de leer el CSV y validar que no haya columnas vacías.
 * La lógica de negocio está en ImportService.
 */
public class CsvLoader {

    public CsvLoader() {
        // CsvLoader ahora es stateless - solo lee CSV
    }

    /**
     * Lee el CSV y retorna un iterable de filas válidas (sin header, sin columnas vacías).
     * La transacción y el procesamiento deben manejarse externamente.
     */
    public void load(InputStream csvStream, ImportService importService, ImportService.ImportStats stats) throws Exception {
        try (CSVReader reader = new CSVReader(new InputStreamReader(csvStream, StandardCharsets.UTF_8))) {
            String[] row;
            boolean header = true;
            while ((row = reader.readNext()) != null) {
                if (header) {
                    header = false;
                    continue;
                }

                // Validar que ninguna columna esté vacía (regla del parcial)
                if (hasEmptyColumn(row)) {
                    continue;
                }

                // Delegar el procesamiento al ImportService
                importService.processRow(row, stats);
            }
        }
    }

    private boolean hasEmptyColumn(String[] row) {
        if (row == null || row.length < 13) return true;
        for (int i = 0; i < 13; i++) {
            if (row[i] == null || row[i].trim().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
