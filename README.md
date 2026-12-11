# Campus Ride Fare & Trip Planner

A Java Swing desktop application for managing routes, drivers, buses, scheduled departures, seat availability, bookings, and revenue reports. The sample data and currency are set up for Kigali, Rwanda (RWF).

## What the project does

The app starts at a home screen. From there, a user can add or review routes and buses, create and update bookings, and view reports. The screens share a MySQL-backed data store, so changes persist between runs.

Typical workflow:

1. Add routes and register drivers.
2. Add buses and assign each active driver to at most one bus.
3. Schedule trips with a route, bus, driver, trip type, start, estimated arrival, and bus-ready time.
4. Take bookings against a specific departure; the screen shows the assigned bus, driver, departure, and remaining seats.

Each route can have multiple buses. A bus has one current route assignment. A trip stores its one-way/return type, start time, estimated arrival, and the time it is available for another assignment.

## Database relationships

| Table | Stores | Relationship |
| --- | --- | --- |
| `routes` | Origin, destination, and base fare | One route can have many buses and trips. |
| `drivers` | Name, unique license, phone, and active status | A driver can be assigned to at most one bus at a time. |
| `buses` | Plate, capacity, fleet status, current route, and optional driver | A bus has many trips; its current driver is unique. |
| `trips` | Route, bus, driver, one-way/return type, start, estimated arrival, return/bus-ready time, and status | The default arrival is one hour after start; the bus-ready time defaults to 30 minutes after arrival. |
| `bookings` | Passenger, seats, fare, and outbound trip | Optional `return_trip_id` links a second departure for round trips. |

`trip_seat_availability` calculates capacity, seats sold, and seats remaining for every trip. `route_fleet_summary` lists all buses assigned to each route.

## Screens and windows

Each screen is a Swing `JFrame` (a desktop window). The home screen opens one selected screen and closes itself. The other screens have a **Home** button to return to the menu.

| Window                                   | Purpose and controls                                                                                                                                                                        |
| ---------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Home** (`Welcome`)                     | Menu for all features and Quit.                                                                                                                                                             |
| **Add Route** (`AddRouteForm`)           | Create a route with start, destination, and positive base fare. Optionally assign a bus, or use **Change existing assignment** and **Apply Assignment** to move a bus to an existing route. |
| **Add Bus** (`AddBusForm`)               | Add a bus with a unique plate, one available driver, seat capacity, and optional route assignment.                                                                                           |
| **Drivers** (`DriversFrame`)             | Register and edit driver details, see their assigned bus, and activate or deactivate drivers. A driver cannot be deactivated while they have an upcoming trip.                      |
| **Trips & Dispatch** (`TripsFrame`)      | Schedule one-way or return trips, review start/arrival/bus-ready times, filter by trip type and status, and advance dispatch status. Trips complete automatically at estimated arrival; buses are schedulable after the turnaround time. |
| **Add Booking** (`AddBookingForm`)       | Book seats on a specific scheduled departure. Shows the departure time, driver, bus, and remaining seats before confirmation.                                                               |
| **View Routes** (`ViewRoutesFrame`)      | Search routes and see all buses assigned to each route. Routes with trip history are protected from deletion.                                                                              |
| **View Buses** (`ViewBusesFrame`)        | Review driver, route, capacity, completed trip count, sold seats, and fleet status. Historical buses are kept by marking them inactive.                                                     |
| **View Bookings** (`ViewBookingsFrame`)  | Search/filter bookings, including their departure, and edit or delete them.                                                                                                                 |
| **Reports & Analytics** (`ReportsFrame`) | View revenue, seats sold, booking count, most popular route, discount savings, bus performance, and income grouped by route and passenger role. Use **Reset / Refresh** to recalculate.     |

The list screens place a search field and category selector above a table, with actions below it. Forms use labeled fields and action buttons at the bottom. Maximizing a screen carries the maximized state to the next screen. The shared `UITheme` class provides the colors, fonts, buttons, tables, and messages used across windows.

## Booking and fare rules

- Base fare is stored per route in RWF.
- Student bookings receive 20% off, Lecturers 15% off, Staff 10% off, and Visitor / Standard bookings no discount.
- Round-trip bookings select a separate scheduled departure on the reverse route. Add the reverse route and schedule a return departure first. Seats are reserved on both trips, and fare is the sum of the two route fares times seats and the role discount.
- Seat count must be positive and cannot exceed the remaining capacity of the selected trip.
- Seat availability is per departure. Seats booked on a different trip with the same bus do not reduce this trip's capacity.
- A bus and driver cannot be assigned to overlapping trips. The bus remains reserved until its bus-ready time, including the 30-minute default turnaround after arrival.
- Route names and bus plate numbers must be unique. Fare and capacity must be positive.

## How the code is organized

This Java project uses Maven and separates model, view, and controller code into packages.

| File                                                                    | Responsibility                                                                                              |
| ----------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| `controllers/Gui.java`                                                  | Main launcher; displays the home window.                                                                    |
| `views/Welcome.java`                                                    | Home menu and navigation to feature windows.                                                                |
| `models/CampusDataStore.java`                                           | Route, driver, bus, trip, and booking models; shared data and calculations.                                 |
| `views/AddRouteForm.java`, `views/AddBusForm.java`, `views/AddBookingForm.java` | Data-entry windows and validation.                                                                    |
| `views/DriversFrame.java`, `views/TripsFrame.java`                      | Driver registry and dispatch board.                                                                          |
| `views/ViewRoutesFrame.java`, `views/ViewBusesFrame.java`, `views/ViewBookingsFrame.java` | Searchable tables and record editing/deletion.                                      |
| `views/ReportsFrame.java`                                               | Displays summary metrics and breakdown tables.                                                             |
| `views/UITheme.java`                                                    | Shared Swing component styling and dialog helpers.                                                          |

The code is grouped into MVC folders: `models/` contains the normalized records and database repository, `views/` contains the Swing windows, and `controllers/` contains the application actions and launcher. The controller handles create, edit, scheduling, assignment, and booking rules and saves through `CampusRepository`. MySQL is required for changes: if it is unavailable at startup, the app displays an error and does not accept unsaved changes. Fix the connection settings and restart the app. When connected to empty tables, the app inserts the demonstration records into MySQL; subsequent launches load those records from the database.

## MySQL setup (phpMyAdmin)

1. Start MySQL and open phpMyAdmin.
2. For a new installation, import `schema.sql` in phpMyAdmin. It creates the normalized `routes`, `drivers`, `buses`, `trips`, and `bookings` tables plus summary views. The app seeds demonstration rows on first connection to an empty database.
3. For an existing normalized database created with the prior schema, back it up and import `migration_v3.sql` once; it adds trip type, estimated arrival, and bus-ready times to existing trips. Existing trips receive a one-hour duration and a 30-minute turnaround.
4. For a database made with the earlier project version, back it up first, then import the updated `migration_v2.sql` once. It renames the old bus and booking tables to `*_legacy`, creates normalized tables with trip timing, and carries existing bookings and trip counts forward. Do not run the old-schema migration on a new database.
5. Install Maven if it is not already installed. `pom.xml` declares and downloads MySQL Connector/J as a project dependency, so you do not need to add the driver JAR manually.
6. Copy `.env.example` to `.env` and edit `.env` with your MySQL login:

```sh
cp .env.example .env
```

`.env` is ignored by Git, while `.env.example` is safe to commit because it only contains placeholders. Set `CAMPUS_DB_USER` and `CAMPUS_DB_PASSWORD` in `.env` to your local MySQL account. Environment variables set in your terminal take priority over values in `.env`. `models/Database.java` is the database repository; `controllers/CampusController.java` handles app operations; Swing windows are in `views/`; and `models/CampusDataStore.java` contains model data.

From the project directory, launch the app with:

```sh
./run.sh
```

The script runs `mvn clean compile exec:java`, which includes the MySQL driver automatically. Maven downloads the driver on the first run, so the computer needs internet access then. Run `mvn compile` if you only want to compile. The launcher is now `controllers.Gui`; `java Gui` is no longer the correct launch command and does not include Maven dependencies.

## Run the application

Install a JDK and Maven, then run from the project directory:

```sh
./run.sh
```

The `*.class` files produced by compilation are ignored by Git. You can also start individual screens during development by running their class if it has its own `main` method; `Gui` is the normal application entry point.

## Current scope and limitations

- The app is a desktop Swing program; it does not provide a web or mobile interface.
- MySQL must be running for data to persist across launches.
- Reports are displayed in the app; there is no export feature.
- The sample drivers and trips are demonstration records, not live fleet data.
- Trip timing is modeled using estimated arrival and turnaround time; actual route-specific travel durations are not calculated automatically.
