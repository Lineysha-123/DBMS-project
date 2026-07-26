# CHANGELOG

Everything below was verified, not just written: the project was compiled with
a real JDK (0 errors) and `sql/schema.sql` plus every new/changed query was
executed against a live MySQL 8.0 instance. The one thing I could **not**
verify in this sandbox is the Swing GUI's actual on-screen rendering
(no working virtual display here) -- the code compiles and the logic is
sound, but please sanity-check the layout/spacing once you run it locally.

## Bugs Fixed

- **`deleteProduct()` hard `DELETE` never actually worked.** Any product
  that had ever appeared on a bill triggered MySQL error 1451 (FK
  constraint), so "delete" only worked on products with zero sales history --
  in a working billing system, that's nearly nothing. Replaced with a real
  **soft delete** (`Is_Deleted` flag): the product disappears from active
  catalog listings while its sales history and referential integrity stay
  intact.
- **`dropCustomerNameIndex()` used curly "smart quotes"** around two
  `println` strings in the original report -- not legal Java, wouldn't
  compile at all. Fixed to straight quotes.
- **Stock was never actually reduced on a sale.** The original code printed
  a comment claiming an `AFTER INSERT` trigger updated stock, but no such
  trigger existed anywhere in the SQL that was run. `AfterBillItemInsert`
  (in `sql/schema.sql`) now really does it, verified end-to-end (insert a
  bill item, confirm `Stock_Quantity` actually decrements).
- **The zero-quantity guard trigger was never created**, only printed to the
  console as a suggestion. `PreventZeroQuantity` now executes via JDBC and
  was confirmed to actually reject a `Quantity <= 0` insert.
- **Raw FK/duplicate-key errors leaking to the user.** `addNewBillItem` now
  turns MySQL 1452 (missing bill/product) and 1062 (duplicate line item)
  into plain-English messages instead of a raw stack trace.
- **`listProductsByPrice()` was dead code** -- fully implemented, never
  wired to any menu option or button. Now menu option 17 / a Reports button.
- **There was no way to add a new product at all.** Update Price, Refill
  Stock, and Remove all assumed a product already existed in the database;
  nothing ever inserted one. Added `BillingDAO.addProduct()`, wired to
  console option 4 and a new "Add New Product" form on the GUI's Products
  tab. Also handles the edge case of re-adding a previously soft-deleted
  product ID by reviving it with the new details rather than failing with
  a duplicate-key error.

## Database Improvements (aligned with the ERD)

- Added **`Is_Deleted`** to `Product_norm` for soft delete, with every
  product-facing query updated to filter it (catalog browsing, GST report,
  top-by-price, reorder forecast). Historical/sales reports intentionally
  still include deleted products, since that's about what happened, not
  what's currently sellable.
- Added **CHECK constraints** (`Price >= 0`, `Stock_Quantity >= 0`) --
  tested that MySQL actually rejects a negative price insert.
- Added a real **`Audit_Log`** table (Action, Details, Created_At) backing
  the new Activity Log tab -- an actual history, not a UI mockup.
- The ERD's "Bill Applies Discount" relationship is now a real
  `Discount_ID` foreign key on `Bill_normal` referencing `Discount_norm`,
  instead of a bare `Discount_Amount` number with no link back to the
  Discount entity (the original report had this as two disconnected
  tables keyed on `Description`, which isn't a valid candidate key).
- Removed the duplicate first-generation tables (`Bill`, `Product`,
  `Discount`, `Bill_Item`) that the original lab notebook created but the
  DAO never queried -- only the normalized `_norm` tables remain.

## New Features Added

- **Dashboard tab**: total customers, active products, total revenue,
  reorder-alert count as stat cards, backed by `getDashboardSummary()`.
- **Activity Log tab**: shows the real Audit_Log contents, refreshable,
  exportable to CSV.
- **Search + sortable columns** on Customers and Products tables
  (`TableRowSorter` + a live filter field).
- **CSV export** on Products, RFM Customer Segments, Smart Reorder
  Forecast, and Activity Log -- no external library, a ~30-line utility.
- **Confirmation dialog** before removing a product, since it's now framed
  correctly as "hide from catalog" rather than an irreversible delete.
- Config file support: `config/db.properties` (gitignored) with
  `config/db.properties.example` committed as a template, on top of the
  existing env-var support.

## Code Quality / Refactoring

- **`AppLogger`**: exceptions now land in a persistent `app.log` file
  (via `java.util.logging`) in addition to the existing console/GUI
  output, instead of only ever appearing once and scrolling away.
- **`ValidationUtils`**: centralizes "must be a positive number," "can't
  be blank," "must be YYYY-MM-DD" checks. The GUI's input handlers went
  from bare `try { Integer.parseInt(...) } catch (NumberFormatException)`
  with a generic message to specific, actionable validation errors.
- **`UIConstants`**: fonts, colors, and spacing pulled into one place so
  the GUI doesn't drift into inconsistent ad-hoc styling tab by tab.
- `DBConnection` now resolves credentials through a clear, documented
  priority order (config file -> env vars -> default) instead of a single
  hardcoded fallback.

## UI/UX Enhancements

- Nimbus look-and-feel (ships with the JDK, no new dependency) instead of
  the default Metal L&F.
- Menu bar (File > Exit, Help > About).
- Consistent padding/typography via `UIConstants` and the new
  `StatCardPanel` component.
- Clearer, action-specific button labels ("Remove Product" instead of
  "Delete Product", matching the soft-delete behavior it now performs).

## Performance

- No N+1 query patterns were present or introduced; all list views use a
  single query. The reorder forecast still runs as one server-side cursor
  (`GenerateOrderList`) rather than N round-trips from Java.
- All DB calls remain on a `SwingWorker` background thread (unchanged from
  the previous pass, re-verified after the rewrite) so the UI never blocks.

## Validation Improvements

- Every GUI numeric/text input now goes through `ValidationUtils` before
  touching the DAO: empty fields, non-numeric IDs, negative prices/
  quantities are all caught with a specific message before a query ever
  runs, rather than surfacing as a raw SQL exception.

## Intentionally NOT Added (and why)

Per the brief's own "avoid unnecessary feature bloat / avoid
over-engineering" instructions:

- **Pagination** -- the dataset (a class mini-project) is small enough
  that a plain table with search/sort covers the real need; pagination
  would add UI complexity without a corresponding usability win here.
- **PDF export / printing** -- would require an external library this
  sandbox has no network path to fetch and verify; CSV export covers the
  "get the data out" need without adding an unverified dependency.
- **Full service/repository-layer rearchitecture** -- `BillingDAO` stays
  as one cohesive class. Splitting it into repository/service/controller
  layers would be a bigger rewrite that doesn't match this project's
  scope, and the brief explicitly asked to improve incrementally rather
  than rewrite.

## Known Follow-Up

- The Swing GUI's actual on-screen layout has **not** been visually
  confirmed in this environment (no working virtual display here, only
  compiled + logic-tested). Please run it locally and flag anything that
  looks off -- spacing, table column widths, etc. -- and I'll fix it.
