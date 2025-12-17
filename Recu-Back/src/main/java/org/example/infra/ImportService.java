package org.example.infra;

import jakarta.persistence.EntityManager;
import org.example.domain.*;
import org.example.repo.*;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Servicio que maneja la lógica de importación de datos desde CSV.
 * Usa los repositorios para obtener o crear entidades.
 */
public class ImportService {

    private final EntityManager em;
    private final ArtistRepository artistRepo;
    private final AlbumRepository albumRepo;
    private final GenreRepository genreRepo;
    private final MediaTypeRepository mediaTypeRepo;
    private final CustomerRepository customerRepo;
    private final TrackRepository trackRepo;
    private final InvoiceRepository invoiceRepo;
    private final InvoiceItemRepository invoiceItemRepo;

    // Caches para evitar consultas repetidas en la misma transacción
    private final Map<String, Artist> artistCache = new HashMap<>();
    private final Map<String, Album> albumCache = new HashMap<>();
    private final Map<String, Genre> genreCache = new HashMap<>();
    private final Map<String, MediaType> mediaTypeCache = new HashMap<>();
    private final Map<String, Customer> customerCache = new HashMap<>();
    private final Map<String, Track> trackCache = new HashMap<>();
    private final Map<String, Invoice> invoiceCache = new HashMap<>();

    public static class ImportStats {
        public int artistsInserted = 0;
        public int albumsInserted = 0;
        public int genresInserted = 0;
        public int mediaTypesInserted = 0;
        public int tracksInserted = 0;
        public int customersInserted = 0;
        public int invoicesInserted = 0;
        public int invoiceItemsInserted = 0;
    }

    public ImportService(EntityManager em) {
        this.em = em;
        this.artistRepo = new ArtistRepository(em);
        this.albumRepo = new AlbumRepository(em);
        this.genreRepo = new GenreRepository(em);
        this.mediaTypeRepo = new MediaTypeRepository(em);
        this.customerRepo = new CustomerRepository(em);
        this.trackRepo = new TrackRepository(em);
        this.invoiceRepo = new InvoiceRepository(em);
        this.invoiceItemRepo = new InvoiceItemRepository(em);
    }

    /**
     * Procesa una fila del CSV e importa los datos.
     * @return true si se procesó correctamente, false si se descartó
     */
    public boolean processRow(String[] row, ImportStats stats) {
        try {
            // Parsear y validar datos
            String customerFirstName = trim(row[0]);
            String customerLastName = trim(row[1]);
            String customerEmail = trim(row[2]);
            String artistName = trim(row[3]);
            String albumTitle = trim(row[4]);
            String genreName = trim(row[5]);
            String mediaTypeName = trim(row[6]);
            String trackName = trim(row[7]);
            Integer duration = parseInt(row[8]);
            Integer size = parseInt(row[9]);
            BigDecimal unitPrice = parseDecimal(row[10]);
            Date invoiceDate = parseDate(row[11]);
            Integer quantity = parseInt(row[12]);

            // Validar que todos los valores sean válidos
            if (duration == null || duration <= 0 || size == null || size <= 0 ||
                    unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0 ||
                    quantity == null || quantity <= 0 || invoiceDate == null) {
                return false;
            }

            // Obtener o crear entidades usando los repositorios
            Artist artist = getOrCreateArtist(artistName, stats);
            Album album = getOrCreateAlbum(albumTitle, artist, stats);
            Genre genre = getOrCreateGenre(genreName, stats);
            MediaType mediaType = getOrCreateMediaType(mediaTypeName, stats);
            Customer customer = getOrCreateCustomer(customerFirstName, customerLastName, customerEmail, stats);
            Track track = getOrCreateTrack(trackName, album, genre, mediaType, duration, size, unitPrice, stats);

            // Crear Invoice (agrupar por customer + fecha del día)
            BigDecimal itemTotal = unitPrice.multiply(new BigDecimal(quantity));
            Invoice invoice = getOrCreateInvoice(customer, invoiceDate, itemTotal, stats);

            // Crear InvoiceItem
            invoiceItemRepo.create(invoice, track, unitPrice, quantity);
            stats.invoiceItemsInserted++;

            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Artist getOrCreateArtist(String name, ImportStats stats) {
        String key = name.toUpperCase(Locale.ROOT);
        if (artistCache.containsKey(key)) {
            return artistCache.get(key);
        }
        Artist existing = artistRepo.findbyName(name);
        boolean isNew = (existing == null);
        Artist artist = artistRepo.getOrCreate(name);
        if (isNew) {
            stats.artistsInserted++;
        }
        artistCache.put(key, artist);
        return artist;
    }

    private Album getOrCreateAlbum(String title, Artist artist, ImportStats stats) {
        String key = (artist.getArtistid() + "|" + title.toUpperCase(Locale.ROOT));
        if (albumCache.containsKey(key)) {
            return albumCache.get(key);
        }
        // Verificar si existía antes
        Album existingBefore = albumRepo.findByTitle(title);
        if (existingBefore != null && artist != null) {
            try {
                var q = em.createQuery(
                        "SELECT a FROM Album a WHERE a.title = :title AND a.artistId = :artist",
                        Album.class);
                q.setParameter("title", title);
                q.setParameter("artist", artist);
                existingBefore = q.getSingleResult();
            } catch (Exception e) {
                existingBefore = null;
            }
        }
        Album album = albumRepo.getOrCreate(title, artist);
        if (existingBefore == null) {
            stats.albumsInserted++;
        }
        albumCache.put(key, album);
        return album;
    }

    private Genre getOrCreateGenre(String name, ImportStats stats) {
        String key = name.toUpperCase(Locale.ROOT);
        if (genreCache.containsKey(key)) {
            return genreCache.get(key);
        }
        Genre existing = genreRepo.findByName(name);
        boolean isNew = (existing == null);
        Genre genre = genreRepo.getOrCreate(name);
        if (isNew) {
            stats.genresInserted++;
        }
        genreCache.put(key, genre);
        return genre;
    }

    private MediaType getOrCreateMediaType(String name, ImportStats stats) {
        String key = name.toUpperCase(Locale.ROOT);
        if (mediaTypeCache.containsKey(key)) {
            return mediaTypeCache.get(key);
        }
        MediaType existing = mediaTypeRepo.findByName(name);
        boolean isNew = (existing == null);
        MediaType mediaType = mediaTypeRepo.getOrCreate(name);
        if (isNew) {
            stats.mediaTypesInserted++;
        }
        mediaTypeCache.put(key, mediaType);
        return mediaType;
    }

    private Customer getOrCreateCustomer(String firstName, String lastName, String email, ImportStats stats) {
        String key = email.toUpperCase(Locale.ROOT);
        if (customerCache.containsKey(key)) {
            return customerCache.get(key);
        }
        Customer existing = customerRepo.findByEmail(email);
        boolean isNew = (existing == null);
        Customer customer = customerRepo.getOrCreate(firstName, lastName, email);
        if (isNew) {
            stats.customersInserted++;
        }
        customerCache.put(key, customer);
        return customer;
    }

    private Track getOrCreateTrack(String name, Album album, Genre genre, MediaType mediaType,
                                   Integer duration, Integer size, BigDecimal unitPrice, ImportStats stats) {
        String key = (album.getAlbumId() + "|" + name.toUpperCase(Locale.ROOT));
        if (trackCache.containsKey(key)) {
            return trackCache.get(key);
        }
        Track existing = trackRepo.findByNameAndAlbum(name, album);
        boolean isNew = (existing == null);
        Track track = trackRepo.getOrCreate(name, album, mediaType, genre, null, duration, size, unitPrice);
        if (isNew) {
            stats.tracksInserted++;
        }
        trackCache.put(key, track);
        return track;
    }

    private Invoice getOrCreateInvoice(Customer customer, Date invoiceDate, BigDecimal total, ImportStats stats) {
        // Agrupar invoices por customer + fecha (mismo día = misma invoice)
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        String dateKey = dateFormat.format(invoiceDate);
        String key = (customer.getEmail().toUpperCase(Locale.ROOT) + "|" + dateKey);

        if (invoiceCache.containsKey(key)) {
            Invoice existing = invoiceCache.get(key);
            existing.setTotal(existing.getTotal().add(total));
            return existing;
        }

        // Buscar si ya existe una invoice para este customer en esta fecha
        Invoice existing = invoiceRepo.findByCustomerAndDate(customer, invoiceDate);
        if (existing != null) {
            existing.setTotal(existing.getTotal().add(total));
            invoiceCache.put(key, existing);
            return existing;
        }

        // Crear nueva invoice
        Invoice invoice = new Invoice();
        invoice.setCustomerId(customer);
        invoice.setInvoiceDate(invoiceDate);
        invoice.setTotal(total);
        em.persist(invoice);
        stats.invoicesInserted++;
        invoiceCache.put(key, invoice);
        return invoice;
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private Integer parseInt(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private BigDecimal parseDecimal(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            return new BigDecimal(value.replace(',', '.').trim()).setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Date parseDate(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            return sdf.parse(value.trim());
        } catch (Exception e) {
            try {
                SimpleDateFormat sdf2 = new SimpleDateFormat("yyyy-MM-dd");
                return sdf2.parse(value.trim());
            } catch (Exception e2) {
                return null;
            }
        }
    }
}

