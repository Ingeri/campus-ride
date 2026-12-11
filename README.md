# Campus Ride Fare & Trip Planner

A Java Swing desktop application for managing routes, drivers, buses, scheduled departures, seat availability, bookings, and revenue reports. The currency is set up for Kigali, Rwanda (RWF).

## What the project does

The app starts at a home screen. From there, a user can add or review routes and buses, create and update bookings, and view reports. The screens share a MySQL-backed data store, so changes persist between runs.

Typical workflow:

1. Add routes and register drivers.
2. Add buses and assign each active driver to at most one bus.
3. Schedule a trip by choosing a route, time, type, and one or more available buses.
4. Take a booking against that trip. The app picks one assigned bus with enough seats and shows its plate on the booking.

Each trip is one scheduled run of a route and can include multiple buses. Each bus has its own driver and capacity; bookings use one bus at a time. A trip stores its one-way/return type, start time, estimated arrival, and bus-ready time. Trips complete automatically at arrival, and buses can be scheduled again after their bus-ready time.

## Database relationships

| Table | Stores | Relationship |
| --- | --- | --- |
| `routes` | Origin, destination, and base fare | One route can have many buses and trips. |
| `drivers` | Name, unique license, phone, and active status | A driver can be assigned to at most one bus at a time. |
| `buses` | Plate, capacity, fleet status, current route, and optional driver | A bus has many trips; its current driver is unique. |
| `trips` | A trip-to-bus assignment, including route, bus, driver, one-way/return type, start, estimated arrival, return/bus-ready time, and status | Rows with the same trip group are one scheduled run; each bus has its own capacity. Default arrival is one hour after start, and bus-ready time defaults to 30 minutes after arrival. |
| `bookings` | Passenger, seats, fare, and outbound trip | Round trips use the same bus on a `RETURN` trip; `return_trip_id` remains for older bookings linked to a separate departure. |

`trip_seat_availability` calculates capacity, seats sold, and seats remaining for every trip. `route_fleet_summary` lists all buses assigned to each route.

## Screens and windows

Each screen is a Swing `JFrame` (a desktop window). The home screen opens one selected screen and closes itself. The other screens have a **Home** button to return to the menu.

| Window                                   | Purpose and controls                                                                                                                                                                        |
| ---------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Home** (`Welcome`)                     | Menu for all features and Quit.                                                                                                                                                             |
| **Add Route** (`AddRouteForm`)           | Create a route with start, destination, and positive base fare. Optionally assign a bus, or use **Change existing assignment** and **Apply Assignment** to move a bus to an existing route. |
| **Add Bus** (`AddBusForm`)               | Add a bus with a unique plate, one available driver, seat capacity, and optional route assignment.                                                                                           |
| **Drivers** (`DriversFrame`)             | Register and edit driver details, see their assigned bus, and activate or deactivate drivers. A driver cannot be deactivated while they have an upcoming trip.                      |
| **Trips & Dispatch** (`TripsFrame`)      | Choose an existing route or add a new route while scheduling. Only available buses assigned to that route are listed. Edit times for scheduled trips, filter by type/status, and advance dispatch status. Validation errors keep the scheduling dialog open. |
| **Add Booking** (`AddBookingForm`)       | Choose a scheduled trip and seat count. Round-trip bookings use the same bus on a `RETURN` trip and show its return time; the app automatically assigns a bus with enough available seats. |
| **View Routes** (`ViewRoutesFrame`)      | Search routes and see all buses assigned to each route. Routes with trip history are protected from deletion.                                                                              |
| **View Buses** (`ViewBusesFrame`)        | Review driver, route, capacity, completed trip count, sold seats, and fleet status. Historical buses are kept by marking them inactive.                                                     |
| **View Bookings** (`ViewBookingsFrame`)  | Search/filter bookings, including departure and bus return times, and edit or delete them.                                                                                                    |
| **Reports & Analytics** (`ReportsFrame`) | View revenue, seats sold, booking count, route/role income, bus performance, and a trip details table listing schedules, buses/drivers, passengers, seats, and remaining capacity. Use **Refresh** to recalculate. |

The list screens place a search field and category selector above a table, with actions below it. Forms use labeled fields and action buttons at the bottom. Maximizing a screen carries the maximized state to the next screen. The shared `UITheme` class provides the colors, fonts, buttons, tables, and messages used across windows.

## Booking and fare rules

- Base fare is stored per route in RWF.
- Student bookings receive 20% off, Lecturers 15% off, Staff 10% off, and Visitor / Standard bookings no discount.
- Round-trip bookings are available on a `RETURN` trip. The same bus returns at the trip's displayed return time, so no second departure is needed; seats are reserved on that bus and the fare includes both legs. Older bookings may still reference a separate reverse-route departure.
- Seat count must be positive and cannot exceed the remaining capacity of the selected trip.
- Seat availability is per departure. Seats booked on a different trip with the same bus do not reduce this trip's capacity.
- A bus and driver cannot be assigned to overlapping trips. The bus remains reserved until its bus-ready time, including the 30-minute default turnaround after arrival.
- Scheduled or boarding trip times can be edited as a group; edits are rejected if the new times overlap another trip for any assigned bus or driver.
- Trip statuses are **Scheduled** (waiting to start), **Boarding** (accepting passengers), **On the way** (departed), **Completed** (estimated arrival reached), and **Cancelled** (will not run).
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
| `views/ReportsFrame.java`                                               | Displays summary metrics, breakdowns, and passenger/bus details for each trip.                              |
| `views/UITheme.java`                                                    | Shared Swing component styling and dialog helpers.                                                          |

The code is grouped into MVC folders: `models/` contains the normalized records and database repository, `views/` contains the Swing windows, and `controllers/` contains the application actions and launcher. The controller handles create, edit, scheduling, assignment, and booking rules and saves through `CampusRepository`. MySQL is required for changes: if it is unavailable at startup, the app displays an error and does not accept unsaved changes. Fix the connection settings and restart the app. New databases start empty; add routes, drivers, and buses before scheduling and booking trips.

## MySQL setup (phpMyAdmin)

1. Start MySQL and open phpMyAdmin.
2. For a new installation, import `schema.sql` in phpMyAdmin. It creates empty normalized `routes`, `drivers`, `buses`, `trips`, and `bookings` tables plus summary views.
3. For an existing normalized database created before trip timing, back it up and run `migration_v3.sql`, then `migration_v4.sql`. For a database that already has trip type and timing fields, run only `migration_v4.sql`. Existing trips sharing route, time, type, and status become one bookable trip group.
4. For a database made with the older bus/booking schema, back it up first, then import the updated `migration_v2.sql` once. It migrates old records directly into the current normalized schema. Do not run it on a database already using the normalized schema or on a new database.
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
- Trip timing is modeled using estimated arrival and turnaround time; actual route-specific travel durations are not calculated automatically.
