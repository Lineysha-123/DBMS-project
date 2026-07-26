# Supermarket Billing System — DBMS Mini Project

A JDBC + MySQL supermarket billing system with both a console menu and a
Swing GUI, built on top of the original mini-project report.

## What's in here

```
supermarket-billing-system/
├── sql/schema.sql                     # normalized schema + sample data + triggers/function/procedures/view/index/audit log
├── config/db.properties.example       # copy to db.properties and fill in your real credentials (gitignored)
├── src/main/java/mini_project/
│   ├── DBConnection.java              # JDBC connection helper (config file -> env vars -> default)
│   ├── AppLogger.java                 # persistent app.log file for exceptions
│   ├── ValidationUtils.java           # shared input validation
│   ├── CsvExportUtil.java             # exports any JTable to CSV
│   ├── UIConstants.java               # shared fonts/colors/spacing
│   ├── StatCardPanel.java             # dashboard stat tile
│   ├── Customer.java                  # POJO used by the GUI
│   ├── Product.java                   # POJO used by the GUI
│   ├── BillingDAO.java                # all SQL logic (bugs fixed + BI + audit log + soft delete)
│   ├── SupermarketBillingSystem.java  # console menu app
│   ├── SupermarketGUI.java            # Swing GUI (8 tabs)
│   ├── BarChartPanel.java             # small self-drawn bar chart, no external library
│   └── PrintStreamToTextArea.java     # routes DAO console output into the GUI's console panel
├── CHANGELOG.md                       # full list of fixes/features from the latest improvement pass
├── .gitignore
└── README.md
```

Every file above was written, compiled (`javac`, OpenJDK 21), and the SQL script
was executed end-to-end against a real MySQL 8.0 instance -- triggers, the
function, both procedures, the view, the CHECK constraints, and the RFM
window-function query were each verified to actually run and return correct
results, not just reviewed by eye. See `CHANGELOG.md` for the detailed,
category-by-category list of what changed in the latest pass (bug fixes,
DB improvements, new features, refactoring, validation).

## 1. Bugs found and fixed in the original code

1. **Compile error** — `dropCustomerNameIndex()` used curly "smart quotes"
   (`" "`) instead of straight quotes (`" "`) around two `println`
   strings. That is not legal Java, so the class (and the whole project)
   **would not compile** as submitted. Fixed to plain double quotes.

2. **Stock was never actually reduced.** `addNewBillItem()` printed
   *"Stock was automatically updated by the AFTER INSERT Trigger"*, but
   no such trigger existed anywhere in the SQL script that was run. A
   real `AfterBillItemInsert` trigger (in `sql/schema.sql`, and also
   creatable from the GUI's Admin tab / console menu option 28) now
   actually decrements `Product_norm.Stock_Quantity` whenever a bill
   item is inserted.

3. **Menu option 26 did nothing.** `createPreventZeroQuantityTrigger()`
   only *printed* the `CREATE TRIGGER` statement to the console instead
   of running it — the trigger was never created by the app itself, you
   had to copy-paste it into the MySQL CLI by hand. It's now executed
   for real via JDBC (`Statement.executeUpdate`; JDBC doesn't need the
   `DELIMITER` trick that the `mysql` CLI needs).

4. **Raw/confusing foreign-key errors.** Adding a bill item for a
   `Bill_ID`/`Product_ID` that doesn't exist used to surface a generic
   `SQLException` message. MySQL error code `1452` (FK violation) is now
   caught and turned into a plain-English message.

5. **Dead code / unused query.** `listProductsByPrice()` (the "Top
   products by price" query) was fully implemented but never wired to
   any menu option. It's now menu option 27 in the console app and a
   button in the GUI's Reports tab.

6. **Duplicate/unused tables cluttering the schema.** The lab notebook
   shows two generations of tables (`Bill`/`Product`/`Discount`/
   `Bill_Item` and the normalized `Bill_normal`/`Product_norm`/
   `Discount_norm`/`Bill_Item_norm`). Only the second set was ever
   queried by the DAO. `sql/schema.sql` only creates the tables that are
   actually used, so a fresh setup isn't confusing.

7. **Hard-coded DB password committed to source.** `DB_PASSWORD` was a
   literal string in `DBConnection.java`, which is exactly what you
   don't want sitting in a public GitHub repo. It now reads from the
   `DB_USER` / `DB_PASSWORD` environment variables, falling back to the
   original demo credentials only if those aren't set.

## 2. Add-ons in this version

- **Full Swing GUI** (`SupermarketGUI.java`) with eight tabs:
  - **Dashboard** — total customers, active products, total revenue, and
    reorder-alert count as stat cards, one refresh button.
  - **Customers** — searchable/sortable table, add a new customer.
  - **Products** — searchable/sortable table, update price, refill stock,
    remove (soft delete — hidden from the catalog, sales history kept),
    CSV export.
  - **Billing** — add an item to a bill, look up a bill's details, look
    up a bill's discount.
  - **Reports** — top customers, top-priced products, GST report,
    quantity sold per product, low-stock order list, best sales day,
    least popular category, customers by category, revenue in a date
    range.
  - **Business Intelligence** — RFM customer segmentation and the smart
    reorder forecast, each with a CSV export button.
  - **Activity Log** — the real Audit_Log contents (every add/update/
    delete action), refreshable and exportable to CSV.
  - **Admin / Setup** — one-click buttons to create the two triggers,
    the view, and the index (handy the first time you set up the DB).
- Background threads for all DB calls so the GUI never freezes while a
  query runs.
- Friendly error/validation dialogs instead of stack traces, and a
  confirmation dialog before removing a product.

## 3. Business Intelligence — what makes this different from a standard billing CRUD app

A "supermarket billing system" is one of the most common DBMS mini-project
topics, so the CRUD/menu part alone won't stand out. What actually
differentiates this version is that it also answers two questions a real
retail manager would ask, using nothing but SQL and honest math (no
fake/black-box "AI"):

**1. Which customers are worth retaining, and which are slipping away?**
`getCustomerSegmentsModel()` runs an RFM (Recency / Frequency / Monetary)
analysis using `NTILE(4)` window functions and classifies every customer
into `Champion`, `Loyal`, `At Risk`, `New`, or `Needs Attention`. This is
the same technique retail and e-commerce companies use to decide who gets
a loyalty offer and who needs a win-back campaign before they churn — a
concrete, explainable business use of the data instead of just displaying
rows.

**2. Which products will run out, and when?**
The original cursor-based low-stock report used a flat rule
(`Stock_Quantity <= 50`). `getSmartReorderModel()` instead computes each
product's actual average daily sales from bill history and predicts
*days until stockout*, labeling urgency as `CRITICAL`, `Reorder Soon`, or
`OK`. A fast-moving ₹20 snack and a slow-moving ₹58,999 laptop shouldn't
be reordered on the same fixed threshold — this fixes that.

Both are visualized in the GUI's **Business Intelligence** tab, including
a small self-drawn bar chart (`BarChartPanel.java`, no external charting
library) showing customer counts per segment.

## 5. Running it
   ```bash
   mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS mini_project"
   mysql -u root -p mini_project < sql/schema.sql
   ```
2. Put the MySQL Connector/J jar on your classpath (download it from
   MySQL's site or via Maven — it's not included here).
3. Set your DB credentials -- either way works, config file is easiest in VS Code:
   - **Config file (recommended):** `cp config/db.properties.example config/db.properties`
     and fill in `db.user` / `db.password`. This file is gitignored, so it
     never gets committed.
   - **Environment variables:**
   ```bash
   export DB_USER=root
   export DB_PASSWORD=your_password_here
   ```
4. Compile and run:
   ```bash
   javac -cp .:mysql-connector-j-<version>.jar -d out src/main/java/mini_project/*.java
   # Console app:
   java -cp out:mysql-connector-j-<version>.jar mini_project.SupermarketBillingSystem
   # GUI app:
   java -cp out:mysql-connector-j-<version>.jar mini_project.SupermarketGUI
   ```
   (Use `;` instead of `:` in the classpath on Windows.)

## 6. Pushing this project to GitHub

From inside this project folder on your own machine:

```bash
git init
git add .
git commit -m "Supermarket Billing System: JDBC console app + Swing GUI"
```

Then create an empty repository on GitHub (no README/license, since you
already have one) — either on github.com via "New repository", or with
the GitHub CLI:

```bash
gh repo create supermarket-billing-system --public --source=. --remote=origin --push
```

If you created the repo on the website instead, connect and push manually:

```bash
git remote add origin https://github.com/<your-username>/supermarket-billing-system.git
git branch -M main
git push -u origin main
```

**Before your first commit**, double-check `DB_PASSWORD` isn't hard-coded
anywhere you're about to push (this version already reads it from an
environment variable for that reason).

## 7. Suggested resume bullet

> Designed and built a retail decision-support platform (Java/JDBC, MySQL,
> Swing) on top of a supermarket billing system — implemented RFM-based
> customer segmentation and demand-driven stockout forecasting using SQL
> window functions, replacing a static reorder threshold; identified and
> fixed a compile-blocking defect and a non-functional stock-tracking
> trigger in the original implementation.

Consider naming the GitHub repo something like `retail-billing-intelligence`
or `smart-supermarket-system` rather than `dbms-mini-project` — the name is
often the first thing a recruiter or interviewer sees.
