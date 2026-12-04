# Campus Ride Fare & Trip Planner

A Java Swing desktop application for managing campus transport routes, buses, passenger bookings, and basic revenue reports. The sample data and currency are set up for Kigali, Rwanda (RWF).

## What the project does

The app starts at a home screen. From there, a user can add or review routes and buses, create and update bookings, and view reports. The screens share a MySQL-backed data store, so changes persist between runs.

Typical workflow:

1. Add routes with a start point, destination, and base fare.
2. Add buses with a plate number, driver, seat capacity, and optional route assignment.
3. Add bookings by choosing a route, a compatible bus, passenger role, and seat count.
4. Review or edit the records in the list screens, then refresh reports to see updated totals.

Routes and buses can be added in either order. A bus may be unassigned; booking only offers buses assigned to the chosen route or buses that are unassigned.

## Screens and windows

Each screen is a Swing `JFrame` (a desktop window). The home screen opens one selected screen and closes itself. The other screens have a **Home** button to return to the menu.

| Window                                   | Purpose and controls                                                                                                                                                                        |
| ---------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Home** (`Welcome`)                     | Menu for all features and Quit.                                                                                                                                                             |
| **Add Route** (`AddRouteForm`)           | Create a route with start, destination, and positive base fare. Optionally assign a bus, or use **Change existing assignment** and **Apply Assignment** to move a bus to an existing route. |
| **Add Bus** (`AddBusForm`)               | Add a bus with unique plate number, driver, positive whole-number capacity, and optional route assignment.                                                                                  |
| **Add Booking** (`AddBookingForm`)       | Create a one-way or round-trip booking. Choose passenger role and number of seats; the fare preview updates as choices change.                                                              |
| **View Routes** (`ViewRoutesFrame`)      | Search/filter routes, edit route details or bus assignment, and delete a route. Deleting a route also unassigns its buses and removes its bookings after confirmation.                      |
| **View Buses** (`ViewBusesFrame`)        | Search/filter buses, edit bus details or assignment, and delete a bus. Deleting a bus also removes its bookings after confirmation.                                                         |
| **View Bookings** (`ViewBookingsFrame`)  | Search/filter, edit, or delete passenger bookings.                                                                                                                                          |
| **Reports & Analytics** (`ReportsFrame`) | View revenue, seats sold, booking count, most popular route, discount savings, bus performance, and income grouped by route and passenger role. Use **Reset / Refresh** to recalculate.     |

The list screens place a search field and category selector above a table, with actions below it. Forms use labeled fields and action buttons at the bottom. The shared `UITheme` class provides the colors, fonts, buttons, tables, and messages used across windows.

## Booking and fare rules

- Base fare is stored per route in RWF.
- Student bookings receive 20% off, Lecturers 15% off, Staff 10% off, and Visitor / Standard bookings no discount.
- A round trip doubles the fare. The calculation is `route base fare × seats × role multiplier × trip multiplier`.
- Seat count must be a positive whole number. New bookings are rejected if they exceed the bus's remaining capacity for that route.
- Editing a booking checks the selected bus assignment and remaining capacity. Bus capacity cannot be reduced below seats already booked.
- Route names and bus plate numbers must be unique. Fare and capacity must be positive.

## How the code is organized

This is a small, flat Java project with no package declarations or external libraries.

| File                                                                    | Responsibility                                                                                              |
| ----------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| `Gui.java`                                                              | Main launcher; displays the home window.                                                                    |
| `Welcome.java`                                                          | Home menu and navigation to feature windows.                                                                |
| `CampusDataStore.java`                                                  | Route, bus, and booking data models; shared lists; lookup and calculation helpers; starting sample records. |
| `AddRouteForm.java`, `AddBusForm.java`, `AddBookingForm.java`           | Data-entry windows and validation.                                                                          |
| `ViewRoutesFrame.java`, `ViewBusesFrame.java`, `ViewBookingsFrame.java` | Searchable tables and record editing/deletion.                                                              |
| `ReportsFrame.java`                                                     | Calculates and displays summary metrics and breakdown tables.                                               |
| `UITheme.java`                                                          | Shared Swing component styling and dialog helpers.                                                          |

The data flow is: a window reads or changes the shared lists in `CampusDataStore`; `Database` loads those lists from MySQL at startup and saves a snapshot after each change. If MySQL is unavailable, the app starts with demonstration data and prints a message in the terminal; after the connection is fixed, that demonstration data is inserted when the database tables are empty.

## MySQL setup (phpMyAdmin)

1. Start MySQL and open phpMyAdmin.
2. Open the **Import** tab, choose `schema.sql` from this project, and run it. It creates the `campus_ride` database and its `routes`, `buses`, and `bookings` tables. The app adds sample records the first time it connects to empty tables.
3. Download MySQL Connector/J and add its JAR to the Java classpath, for example at `lib/mysql-connector-j.jar`.
4. Set connection environment variables if your MySQL login differs from the defaults:

```sh
export CAMPUS_DB_URL='jdbc:mysql://localhost:3306/campus_ride?useSSL=false&serverTimezone=UTC'
export CAMPUS_DB_USER='root'
export CAMPUS_DB_PASSWORD='your_mysql_password'
```

The default is user `root` with an empty password. Change these values to match your MySQL account. The JDBC code is in `Database.java`.

Compile and start with the connector JAR on the classpath (adjust the JAR path if needed):

```sh
javac -cp 'lib/mysql-connector-j.jar:.' *.java
java -cp 'lib/mysql-connector-j.jar:.' Gui
```

On Windows, use `;` instead of `:` in the classpath. Without the driver JAR, the app can still open with demonstration data but cannot save to MySQL.

## Run the application

Install a JDK, then run these commands from the project directory:

```sh
javac *.java
java Gui
```

The `*.class` files produced by compilation are ignored by Git. You can also start individual screens during development by running their class if it has its own `main` method; `Gui` is the normal application entry point.

## Current scope and limitations

- The app is a desktop Swing program; it does not provide a web or mobile interface.
- MySQL must be running for data to persist across launches.
- Reports are displayed in the app; there is no export feature.
- The sample records are for demonstration and are not loaded from a live transport system.
- Route assignment is represented by one route string on each bus. This is a simple model, not a schedule or live vehicle-tracking system.
