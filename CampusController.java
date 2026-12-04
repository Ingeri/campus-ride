/** Coordinates application startup and persistence for the Swing views. */
public final class CampusController {
    private static final CampusRepository repository = new Database();
    private static boolean initialized;
    private static boolean databaseAvailable;
    private static boolean saveWarningShown;

    private CampusController() { }

    public static synchronized void initialize() {
        if (initialized) return;
        databaseAvailable = repository.load();
        initialized = true;
        if (!databaseAvailable) {
            System.err.println("MySQL storage is disabled. Run with the MySQL Connector/J dependency and check CAMPUS_DB_URL, CAMPUS_DB_USER, and CAMPUS_DB_PASSWORD.");
        }
    }

    /** Called by views after a validated model change. */
    public static synchronized void saveChanges() {
        initialize();
        if (databaseAvailable && !repository.save() && !saveWarningShown) {
            saveWarningShown = true;
            System.err.println("Could not save to MySQL. Check the database connection and credentials.");
        }
    }
}
