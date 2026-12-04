package models;

/** Persistence boundary between the application and its database. */
public interface CampusRepository {
    boolean load();
    boolean save();
}
