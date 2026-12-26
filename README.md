# Smart Fridge — Android Inventory & Food Waste Manager

An offline-first Android application built in Java for household food inventory management,
expiration tracking, meal planning, and food waste reduction. Designed around a clean logical 3-tier
architecture with a local Room (SQLite) relational database and automated background notifications.

> **Note:** The application UI is currently in Serbian. Codebase, architecture, and documentation
> are in English, with full multi-language UI localization (`strings.xml`) planned for a future
> release.

---

## Key Features

* **Multi-Fridge Visual Layout:** Create and customize multiple storage units (single-door fridge,
  chest freezer, upright freezer, combined fridge/freezer, and side-by-side) with configurable
  shelves, drawers, and compartments.
* **Inventory & Expiry Tracking:** Track items with quantities, measurement units (`pcs`, `g`, `kg`,
  `ml`, `L`), expiration dates, notes, and local product photos. Visual traffic-light indicators
  highlight fresh, expiring soon, and expired items at a glance.
* **Real-Time Search & Filtering:** Search stock dynamically, sort items, and filter by food
  categories. Quickly adjust item quantities (`-` / `+`) or log removal reasons (*consumed*,
  *discarded*, or *entry mistake*).
* **Decoupled Product Catalog & Categories:** Central product catalog separated from active
  inventory, allowing multiple batches of the same product with different expiration dates and
  custom food categories.
* **Smart Shopping List (To-Buy):** Add products from the catalog while viewing live in-fridge
  quantities to prevent duplicate purchases, or create new products on the fly. Transfer checked
  items directly into the fridge with one tap.
* **Recipes & Weekly Meal Planner:** Define meals with required ingredients and quantities,
  automatically cross-checked against current stock to highlight missing items. Schedule breakfast,
  lunch, and dinner across the week and push all missing weekly ingredients to the shopping list in
  one click.
* **Consumption & Waste Analytics:** View consumed-to-wasted food ratios based on item history and
  identify products that most frequently expire unused.
* **Automated Notifications & Settings:** Daily background expiration checks powered by
  `WorkManager`, with configurable notification time, customizable warning thresholds (1–14 days),
  and Dark Mode support.

---

## Architecture

The project follows a **logical 3-tier architecture** separating UI rendering, business logic, and
local persistence:

| Layer                    | Packages                                   | Responsibilities                                                                                                                    |
|:-------------------------|:-------------------------------------------|:------------------------------------------------------------------------------------------------------------------------------------|
| **Presentation (UI)**    | `MainActivity`, `ui.*`, `catalog.*`        | Fragments, adapters, input validation, dialogs, and navigation drawer                                                               |
| **Business Logic (BLL)** | `service.*`, `util.*`, `worker.*`          | `FridgeService`, `ShoppingService`, `MealPlanService`, `CatalogService`, unit conversion, weekly plan sync, and `ExpiryCheckWorker` |
| **Data Access (DAL)**    | `data.database`, `data.dao`, `data.entity` | Room `AppDatabase`, `FridgeDao`, relational `@Entity` tables, and display projections                                               |

*Images are stored as local file paths in internal app storage rather than database BLOBs for
performance and lightweight queries.*

---

## Tech Stack

* **Language:** Java
* **Platform:** Android SDK (Fragments, Navigation Drawer, Portrait & Landscape support)
* **Database:** Room Persistence Library (SQLite) + `LiveData`
* **Background Processing:** AndroidX `WorkManager`
* **UI Components:** Material Design Components, RecyclerView, Custom Drawables & 9-Patch layouts

---

## Screenshots

|              Visual Fridge Layout               |          Inventory & Expiry Status           |                Weekly Meal Planner                |           Waste Analytics            |
|:-----------------------------------------------:|:--------------------------------------------:|:-------------------------------------------------:|:------------------------------------:|
| ![Visual Fridge](screenshots/fridge_visual.jpg) | ![Inventory](screenshots/inventory_list.jpg) | ![Weekly Planner](screenshots/weekly_planner.jpg) | ![Statistics](screenshots/stats.jpg) |

---

## Getting Started

1. Download or clone this repository and open the project in **Android Studio**.
2. Wait for Gradle to sync all dependencies.
3. Run the app on an Android emulator or physical device (Android 8.0+ recommended).