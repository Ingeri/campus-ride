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

The MVC structure is: Swing windows are the views, `CampusDataStore` is the model, and `CampusController` coordinates startup and saving through the `CampusRepository` interface implemented by `Database`. If MySQL is unavailable, the app uses demonstration data for that run and reports the connection issue in the terminal; data changes are saved when storage is connected. When connected to empty tables, the app inserts the demonstration records.

## MySQL setup (phpMyAdmin)

1. Start MySQL and open phpMyAdmin.
2. Open the **Import** tab, choose `schema.sql` from this project, and run it. It creates the `campus_ride` database and its `routes`, `buses`, and `bookings` tables. The app adds sample records the first time it connects to empty tables.
3. Install Maven if it is not already installed. `pom.xml` declares and downloads MySQL Connector/J as a project dependency, so you no longer need to find and add the driver JAR by hand.
4. Set connection environment variables for your MySQL login:

```sh
export CAMPUS_DB_URL='jdbc:mysql://localhost:3306/campus_ride?useSSL=false&serverTimezone=UTC'
export CAMPUS_DB_USER='root'
export CAMPUS_DB_PASSWORD='your_mysql_password'
```

The defaults are user `root` with an empty password. Change these values to match your local MySQL account. Keep the password in the environment variable rather than in Java source. `Database.java` is the database repository; `CampusController.java` coordinates startup and saves; Swing windows are the views and `CampusDataStore.java` is the model.

From the project directory, launch the app with:

```sh
./run.sh
```

The script runs `mvn compile exec:java`, which includes the MySQL driver automatically. Run `mvn compile` if you only want to compile. The command `java Gui` by itself does not include Maven dependencies, so it will not find the MySQL driver.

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
- The sample records are for demonstration and are not loaded from a live transport system.
- Route assignment is represented by one route string on each bus. This is a simple model, not a schedule or live vehicle-tracking system.
