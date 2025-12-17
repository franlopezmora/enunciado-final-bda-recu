package org.example;

import jakarta.persistence.EntityManager;
import org.example.domain.Invoice;
import org.example.infra.CsvLoader;
import org.example.infra.DbInitializer;
import org.example.infra.ImportService;
import org.example.infra.LocalEntityManagerProvider;

import java.util.List;

public class App {

    public static void main(String[] args) {
        try {
            // 1. Inicializar BD
            DbInitializer.init();
            System.out.println("[OK] Base de datos inicializada");

            var emf = LocalEntityManagerProvider.get();
            try (EntityManager em = emf.createEntityManager()) {
                // 2. Importar CSV
                CsvLoader loader = new CsvLoader();
                ImportService importService = new ImportService(em);
                ImportService.ImportStats stats = new ImportService.ImportStats();

                try (var is = App.class.getResourceAsStream("/data/data.csv")) {
                    if (is == null) {
                        System.out.println("[ERROR] No se encontró /data/data.csv en resources");
                        return;
                    }
                    
                    // Manejar transacción en App
                    var tx = em.getTransaction();
                    tx.begin();
                    try {
                        loader.load(is, importService, stats);
                        tx.commit();
                    } catch (Exception e) {
                        if (tx.isActive()) tx.rollback();
                        throw e;
                    }
                }

                // ============================================================
                // INFORME 1 - Resultado de la importación
                // ============================================================
                System.out.println("\n==========================================");
                System.out.println("INFORME 1 - Resultado de la importación");
                System.out.println("==========================================");
                System.out.println("Total de artistas insertados: " + stats.artistsInserted);
                System.out.println("Total de álbumes insertados: " + stats.albumsInserted);
                System.out.println("Total de géneros insertados: " + stats.genresInserted);
                System.out.println("Total de media types insertados: " + stats.mediaTypesInserted);
                System.out.println("Total de tracks insertados: " + stats.tracksInserted);
                System.out.println("Total de customers insertados: " + stats.customersInserted);
                System.out.println("Total de invoices insertadas: " + stats.invoicesInserted);
                System.out.println("Total de invoice items insertados: " + stats.invoiceItemsInserted);

                // ============================================================
                // INFORME 2 - Listado de Invoices más rentables (menores montos)
                // ============================================================
                System.out.println("\n==========================================");
                System.out.println("INFORME 2 - Listado de Invoices más rentables");
                System.out.println("(10 facturas con menores montos, ordenadas de mayor a menor)");
                System.out.println("==========================================");

                List<Invoice> invoices = em.createQuery(
                        "SELECT i FROM Invoice i ORDER BY i.total ASC", Invoice.class)
                        .setMaxResults(10)
                        .getResultList();

                java.text.SimpleDateFormat dateFormat = new java.text.SimpleDateFormat("yyyy-MM-dd");
                for (Invoice invoice : invoices) {
                    System.out.printf("ID: %d | Fecha: %s | Cliente: %s %s | Total: %.2f%n",
                            invoice.getInvoiceId(),
                            dateFormat.format(invoice.getInvoiceDate()),
                            invoice.getCustomerId().getFirstName(),
                            invoice.getCustomerId().getLastName(),
                            invoice.getTotal().doubleValue());
                }

                // ============================================================
                // INFORME 3 - Cantidad de ventas por Canción
                // ============================================================
                System.out.println("\n==========================================");
                System.out.println("INFORME 3 - Cantidad de ventas por Canción");
                System.out.println("(5 canciones con mayor cantidad vendida)");
                System.out.println("==========================================");

                List<Object[]> topTracks = em.createQuery(
                        "SELECT t.name, g.name, m.name, SUM(ii.quantity) as totalVendido " +
                                "FROM InvoiceItem ii " +
                                "JOIN ii.trackId t " +
                                "LEFT JOIN t.genre g " +
                                "JOIN t.mediaType m " +
                                "GROUP BY t.name, g.name, m.name " +
                                "ORDER BY totalVendido DESC", Object[].class)
                        .setMaxResults(5)
                        .getResultList();

                for (Object[] row : topTracks) {
                    String trackName = (String) row[0];
                    String genreName = row[1] != null ? (String) row[1] : "Sin género";
                    String mediaTypeName = (String) row[2];
                    Long cantidadVendida = ((Number) row[3]).longValue();
                    System.out.printf("Canción: %s | Género: %s | Media Type: %s | Cantidad Vendida: %d%n",
                            trackName, genreName, mediaTypeName, cantidadVendida);
                }

                System.out.println("\n[OK] Proceso completado exitosamente");
            }
        } catch (Exception e) {
            System.out.println("[FAIL] Error durante la ejecución");
            e.printStackTrace();
        }
    }
}
