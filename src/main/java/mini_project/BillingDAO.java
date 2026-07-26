package mini_project;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class BillingDAO {

    // ---------------------------------------------------------------
    // Simple result-row types for the BI reports
    // ---------------------------------------------------------------

    public static class CustomerSegment {
        public final int customerId;
        public final String name;
        public final int recencyDays;
        public final int frequency;
        public final double monetary;
        public final String segment;

        public CustomerSegment(int customerId, String name, int recencyDays,
                               int frequency, double monetary, String segment) {
            this.customerId = customerId;
            this.name = name;
            this.recencyDays = recencyDays;
            this.frequency = frequency;
            this.monetary = monetary;
            this.segment = segment;
        }
    }

    public static class ReorderItem {
        public final int productId;
        public final String name;
        public final int currentStock;
        public final double avgDailySales;
        public final double daysUntilStockout;
        public final String urgency;
        public final int suggestedOrder;

        public ReorderItem(int productId, String name, int currentStock, double avgDailySales,
                           double daysUntilStockout, String urgency, int suggestedOrder) {
            this.productId = productId;
            this.name = name;
            this.currentStock = currentStock;
            this.avgDailySales = avgDailySales;
            this.daysUntilStockout = daysUntilStockout;
            this.urgency = urgency;
            this.suggestedOrder = suggestedOrder;
        }
    }

    public static class DashboardSummary {
        public final int totalCustomers;
        public final int activeProducts;
        public final double totalRevenue;
        public final int lowStockAlerts;

        public DashboardSummary(int totalCustomers, int activeProducts, double totalRevenue, int lowStockAlerts) {
            this.totalCustomers = totalCustomers;
            this.activeProducts = activeProducts;
            this.totalRevenue = totalRevenue;
            this.lowStockAlerts = lowStockAlerts;
        }
    }

    public static class AuditEntry {
        public final String action;
        public final String details;
        public final String timestamp;

        public AuditEntry(String action, String details, String timestamp) {
            this.action = action;
            this.details = details;
            this.timestamp = timestamp;
        }
    }

    public static class OperationResult {
        public final boolean success;
        public final String message;

        private OperationResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public static OperationResult ok(String message) { return new OperationResult(true, message); }
        public static OperationResult fail(String message) { return new OperationResult(false, message); }
    }

    /** One line item on a bill, joined with product details for display. New: needed so a
     *  bill's contents can actually be viewed/verified once bills are built up over multiple
     *  addNewBillItem/removeBillItem calls instead of being pre-seeded in one INSERT. */
    public static class BillItemRow {
        public final int productId;
        public final String productName;
        public final int quantity;
        public final double unitPrice;
        public final double lineTotal;

        public BillItemRow(int productId, String productName, int quantity, double unitPrice) {
            this.productId = productId;
            this.productName = productName;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
            this.lineTotal = unitPrice * quantity;
        }
    }

    // ---------------------------------------------------------------
    // Audit log
    // ---------------------------------------------------------------

    private void logAudit(String action, String details) {
        String sql = "INSERT INTO Audit_Log (Action, Details) VALUES (?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, action);
            pstmt.setString(2, details);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            AppLogger.warn("Could not write audit log entry for '" + action + "': " + e.getMessage());
        }
    }

    public List<AuditEntry> getRecentAuditLog(int limit) {
        List<AuditEntry> entries = new ArrayList<>();
        String sql = "SELECT Action, Details, Created_At FROM Audit_Log ORDER BY Created_At DESC LIMIT ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, limit);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    entries.add(new AuditEntry(rs.getString("Action"), rs.getString("Details"),
                            String.valueOf(rs.getTimestamp("Created_At"))));
                }
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (getRecentAuditLog): " + e.getMessage());
            AppLogger.error("getRecentAuditLog failed", e);
        }
        return entries;
    }

    // ---------------------------------------------------------------
    // Core DML
    // ---------------------------------------------------------------

    public void addCustomer(int customerId, String name) {
        String sql = "INSERT INTO Customer (Customer_ID, Name) VALUES (?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, customerId);
            pstmt.setString(2, name);
            if (pstmt.executeUpdate() > 0) {
                System.out.println("Customer added successfully. ID: " + customerId + ", Name: " + name);
                logAudit("ADD_CUSTOMER", "Customer ID " + customerId + " (" + name + ")");
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                System.err.println("Error: Customer ID " + customerId + " already exists.");
            } else {
                System.err.println("SQL Error (addCustomer): " + e.getMessage());
                AppLogger.error("addCustomer failed", e);
            }
        }
    }

    public List<Customer> getAllCustomers() {
        List<Customer> customers = new ArrayList<>();
        String sql = "SELECT Customer_ID, Name FROM Customer ORDER BY Customer_ID";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                customers.add(new Customer(rs.getInt("Customer_ID"), rs.getString("Name")));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (getAllCustomers): " + e.getMessage());
        }
        return customers;
    }

    public void displayAllCustomers() {
        System.out.println("\n--- All Registered Customers ---");
        for (Customer c : getAllCustomers()) {
            System.out.printf("| %-10d | %-20s |\n", c.getCustomerId(), c.getName());
        }
    }

    public void countTotalCustomers() {
        String sql = "SELECT COUNT(Customer_ID) AS TotalCustomers FROM Customer";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                System.out.printf("Total Registered Customers: %d\n", rs.getInt("TotalCustomers"));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (countTotalCustomers): " + e.getMessage());
        }
    }

    public OperationResult addProduct(int productId, String name, String category, double price, int stockQuantity) {
        OperationResult revived = reviveIfSoftDeleted(productId, name, category, price, stockQuantity);
        if (revived != null) {
            return revived;
        }
        String sql = "INSERT INTO Product_norm (Product_ID, Name, Category, Price, Stock_Quantity) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, productId);
            pstmt.setString(2, name);
            pstmt.setString(3, category);
            pstmt.setDouble(4, price);
            pstmt.setInt(5, stockQuantity);
            if (pstmt.executeUpdate() > 0) {
                String msg = String.format("Product added: ID %d, %s (%s), price %.2f, stock %d.",
                        productId, name, category, price, stockQuantity);
                System.out.println(msg);
                logAudit("ADD_PRODUCT", "Product ID " + productId + " (" + name + ")");
                return OperationResult.ok(msg);
            }
            return OperationResult.fail("Insert did not affect any rows.");
        } catch (SQLException e) {
            String msg;
            if (e.getErrorCode() == 1062) {
                msg = "Product ID " + productId + " already exists and is active.";
            } else if (e.getErrorCode() == 1452) {
                msg = "Category '" + category + "' does not exist. Valid categories are defined in "
                        + "Product_Category_GST (e.g. Dairy, Snacks, Beverages, Electronics, Furniture, "
                        + "Stationery, Cleaning, Fruits) -- check spelling and capitalization.";
            } else {
                msg = "Database error: " + e.getMessage();
                AppLogger.error("addProduct failed", e);
            }
            System.err.println("Error: " + msg);
            return OperationResult.fail(msg);
        }
    }

    private OperationResult reviveIfSoftDeleted(int productId, String name, String category, double price, int stockQuantity) {
        String checkSql = "SELECT Is_Deleted FROM Product_norm WHERE Product_ID = ?";
        String reviveSql = "UPDATE Product_norm SET Name = ?, Category = ?, Price = ?, "
                + "Stock_Quantity = ?, Is_Deleted = 0 WHERE Product_ID = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
            checkStmt.setInt(1, productId);
            try (ResultSet rs = checkStmt.executeQuery()) {
                if (!rs.next() || rs.getInt("Is_Deleted") == 0) {
                    return null;
                }
            }
            try (PreparedStatement reviveStmt = conn.prepareStatement(reviveSql)) {
                reviveStmt.setString(1, name);
                reviveStmt.setString(2, category);
                reviveStmt.setDouble(3, price);
                reviveStmt.setInt(4, stockQuantity);
                reviveStmt.setInt(5, productId);
                reviveStmt.executeUpdate();
                String msg = "Product ID " + productId + " was previously removed -- revived with new details.";
                System.out.println(msg);
                logAudit("ADD_PRODUCT", "Product ID " + productId + " (" + name + ") revived from removed state");
                return OperationResult.ok(msg);
            }
        } catch (SQLException e) {
            String msg = "Could not check whether Product ID " + productId + " was previously removed: " + e.getMessage();
            System.err.println("Error: " + msg);
            AppLogger.error("addProduct revive check failed", e);
            return OperationResult.fail(msg);
        }
    }

    public List<Product> getAllProducts() {
        List<Product> products = new ArrayList<>();
        String sql = "SELECT Product_ID, Name, Category, Price, Stock_Quantity FROM Product_norm "
                + "WHERE Is_Deleted = 0 ORDER BY Product_ID";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                products.add(new Product(rs.getInt("Product_ID"), rs.getString("Name"),
                        rs.getString("Category"), rs.getDouble("Price"), rs.getInt("Stock_Quantity")));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (getAllProducts): " + e.getMessage());
            AppLogger.error("getAllProducts failed", e);
        }
        return products;
    }

    public void displayCurrentProductPrice(int productId) {
        String sql = "SELECT Name, Price FROM Product_norm WHERE Product_ID = ? AND Is_Deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, productId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    System.out.printf("Current Price: Product ID %d (%s) is %.2f\n",
                            productId, rs.getString("Name"), rs.getDouble("Price"));
                } else {
                    System.out.println("Product ID " + productId + " not found.");
                }
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (displayCurrentProductPrice): " + e.getMessage());
        }
    }

    public void updateProductPrice(int productId, double newPrice) {
        String sql = "UPDATE Product_norm SET Price = ? WHERE Product_ID = ? AND Is_Deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setDouble(1, newPrice);
            pstmt.setInt(2, productId);
            if (pstmt.executeUpdate() > 0) {
                System.out.printf("Product %d price updated to %.2f.\n", productId, newPrice);
                logAudit("UPDATE_PRICE", "Product ID " + productId + " -> " + newPrice);
            } else {
                System.out.println("Product ID not found for price update.");
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (updateProductPrice): " + e.getMessage());
            AppLogger.error("updateProductPrice failed", e);
        }
    }

    public void deleteProduct(int productId) {
        String sql = "UPDATE Product_norm SET Is_Deleted = 1 WHERE Product_ID = ? AND Is_Deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, productId);
            if (pstmt.executeUpdate() > 0) {
                System.out.println("Product ID " + productId + " removed from the active catalog.");
                logAudit("DELETE_PRODUCT", "Product ID " + productId + " soft-deleted");
            } else {
                System.out.println("Product ID " + productId + " not found or already removed.");
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (deleteProduct): " + e.getMessage());
            AppLogger.error("deleteProduct failed", e);
        }
    }

    // ---------------------------------------------------------------
    // Billing transactions
    // ---------------------------------------------------------------

    /** New: opens a brand-new bill via the CreateBill procedure and returns its generated
     *  Bill_ID, or null on failure. Previously there was no way to create a Bill_normal row
     *  at all -- the app could only append items to the 15 pre-seeded bills. */
    public Integer createBill(int customerId, String billDate, Integer discountId) {
        String sql = "{call CreateBill(?, ?, ?, ?)}";
        try (Connection conn = DBConnection.getConnection();
             CallableStatement cstmt = conn.prepareCall(sql)) {
            cstmt.setInt(1, customerId);
            cstmt.setString(2, billDate);
            if (discountId == null) {
                cstmt.setNull(3, Types.INTEGER);
            } else {
                cstmt.setInt(3, discountId);
            }
            cstmt.registerOutParameter(4, Types.INTEGER);
            cstmt.execute();
            int newBillId = cstmt.getInt(4);
            System.out.printf("New bill created. Bill ID: %d (Customer %d, Date %s)\n",
                    newBillId, customerId, billDate);
            logAudit("CREATE_BILL", "Bill ID " + newBillId + " for Customer " + customerId);
            return newBillId;
        } catch (SQLException e) {
            if (e.getErrorCode() == 1452) {
                System.err.println("Error: Customer ID " + customerId + " does not exist.");
            } else if (e.getErrorCode() == 1305) {
                System.err.println("PL/SQL Error (createBill): ensure the CreateBill PROCEDURE exists. "
                        + e.getMessage());
            } else {
                System.err.println("SQL Error (createBill): " + e.getMessage());
                AppLogger.error("createBill failed", e);
            }
            return null;
        }
    }

    /** Changed: now uses ON DUPLICATE KEY UPDATE so adding a product that is already on the
     *  bill increments its quantity instead of failing on the (Bill_ID, Product_ID) composite
     *  key. Stock sufficiency and total recalculation are handled entirely by the database
     *  triggers (PreventZeroQuantity / PreventZeroQuantityOnUpdate and the AfterBillItem*
     *  triggers) -- if a trigger rejects the operation it raises SQLSTATE 45000, which is
     *  caught below and shown as a clean message. */
    public void addNewBillItem(int billId, int productId, int quantity) {
        String sql = "INSERT INTO Bill_Item_norm (Bill_ID, Product_ID, Quantity) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE Quantity = Quantity + VALUES(Quantity)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, billId);
            pstmt.setInt(2, productId);
            pstmt.setInt(3, quantity);
            if (pstmt.executeUpdate() > 0) {
                System.out.printf("Bill %d updated: added %d units of Product %d.\n", billId, quantity, productId);
                System.out.println("(Stock and bill totals were updated automatically by database triggers.)");
                logAudit("ADD_BILL_ITEM", "Bill " + billId + ", Product " + productId + ", Qty " + quantity);
            }
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState())) {
                System.err.println("Error: " + e.getMessage());
            } else if (e.getErrorCode() == 1452) {
                System.err.println("Error: Bill ID " + billId + " or Product ID " + productId
                        + " does not exist -- check both before adding an item.");
            } else {
                System.err.println("SQL Error (addNewBillItem): " + e.getMessage());
                AppLogger.error("addNewBillItem failed", e);
            }
        }
    }

    /** New: removes a line item from a bill. Stock is restored and the bill's totals are
     *  recomputed automatically by the AfterBillItemDelete trigger. Previously there was no
     *  way to remove an item from a bill at all. */
    public void removeBillItem(int billId, int productId) {
        String sql = "DELETE FROM Bill_Item_norm WHERE Bill_ID = ? AND Product_ID = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, billId);
            pstmt.setInt(2, productId);
            if (pstmt.executeUpdate() > 0) {
                System.out.printf("Removed Product %d from Bill %d.\n", productId, billId);
                System.out.println("(Stock and bill totals were updated automatically by database triggers.)");
                logAudit("REMOVE_BILL_ITEM", "Bill " + billId + ", Product " + productId);
            } else {
                System.out.println("No such item found on Bill " + billId + " for Product " + productId + ".");
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (removeBillItem): " + e.getMessage());
            AppLogger.error("removeBillItem failed", e);
        }
    }

    /** New: lists the line items on a bill, joined with product name and price, so a bill's
     *  contents can actually be reviewed -- there was previously no way to see anything below
     *  the bill header. */
    public List<BillItemRow> getBillItems(int billId) {
        List<BillItemRow> items = new ArrayList<>();
        String sql = "SELECT bi.Product_ID, p.Name, bi.Quantity, p.Price FROM Bill_Item_norm bi "
                + "JOIN Product_norm p ON bi.Product_ID = p.Product_ID WHERE bi.Bill_ID = ? ORDER BY bi.Product_ID";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, billId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    items.add(new BillItemRow(rs.getInt("Product_ID"), rs.getString("Name"),
                            rs.getInt("Quantity"), rs.getDouble("Price")));
                }
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (getBillItems): " + e.getMessage());
            AppLogger.error("getBillItems failed", e);
        }
        return items;
    }

    public void displayBillDetails(int billId) {
        String sql = "SELECT * FROM Bill_normal WHERE Bill_ID = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, billId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    System.out.printf("\n--- Bill %d Details ---\n", billId);
                    System.out.printf("Customer ID: %d, Date: %s\n", rs.getInt("Customer_ID"), rs.getDate("Bill_Date"));
                    System.out.printf("Total: %.2f, Discount: %.2f, GST: %.2f, Net Amount: %.2f\n",
                            rs.getDouble("Total_Amount"), rs.getDouble("Discount_Amount"),
                            rs.getDouble("GST_Amount"), rs.getDouble("Net_Amount"));
                } else {
                    System.out.println("Bill ID " + billId + " not found.");
                }
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (displayBillDetails): " + e.getMessage());
        }
    }

    public void displayCustomerBillTotal(int billId) {
        String sql = "SELECT C.Name, B.Net_Amount FROM Customer C "
                + "JOIN Bill_normal B ON C.Customer_ID = B.Customer_ID WHERE B.Bill_ID = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, billId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    System.out.printf("Bill ID %d was paid by %s for a net total of %.2f\n",
                            billId, rs.getString("Name"), rs.getDouble("Net_Amount"));
                } else {
                    System.out.println("Bill ID " + billId + " not found.");
                }
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (displayCustomerBillTotal): " + e.getMessage());
        }
    }

    public void findBillsByDate(String date) {
        String sql = "SELECT Bill_ID, Net_Amount, Customer_ID FROM Bill_normal WHERE Bill_Date = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, date);
            try (ResultSet rs = pstmt.executeQuery()) {
                System.out.printf("\n--- Bills Processed on %s ---\n", date);
                boolean found = false;
                while (rs.next()) {
                    System.out.printf("Bill ID: %d, Customer ID: %d, Net Amount: %.2f\n",
                            rs.getInt("Bill_ID"), rs.getInt("Customer_ID"), rs.getDouble("Net_Amount"));
                    found = true;
                }
                if (!found) System.out.printf("No bills found for the date %s.\n", date);
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (findBillsByDate): " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------
    // Reports
    // ---------------------------------------------------------------

    public void calculateTotalRevenue(String startDate, String endDate) {
        String sql = "SELECT SUM(Net_Amount) AS TotalRevenue FROM Bill_normal WHERE Bill_Date BETWEEN ? AND ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, startDate);
            pstmt.setString(2, endDate);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    System.out.printf("Total Revenue from %s to %s: %.2f\n",
                            startDate, endDate, rs.getDouble("TotalRevenue"));
                }
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (calculateTotalRevenue): " + e.getMessage());
        }
    }

    public void findTopCustomers() {
        String sql = "SELECT C.Name, SUM(B.Net_Amount) AS TotalSpent FROM Customer C "
                + "JOIN Bill_normal B ON C.Customer_ID = B.Customer_ID "
                + "GROUP BY C.Name ORDER BY TotalSpent DESC LIMIT 5";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            System.out.println("\n--- Top 5 Valued Customers ---");
            int rank = 1;
            while (rs.next()) {
                System.out.printf("%d. %s - Spent: %.2f\n", rank++, rs.getString("Name"), rs.getDouble("TotalSpent"));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (findTopCustomers): " + e.getMessage());
        }
    }

    public void listProductsByPrice() {
        String sql = "SELECT Name, Price, Stock_Quantity FROM Product_norm WHERE Is_Deleted = 0 ORDER BY Price DESC LIMIT 5";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            System.out.println("\n--- Top 5 Products by Price ---");
            while (rs.next()) {
                System.out.printf("%-20s Price: %.2f, Stock: %d\n",
                        rs.getString("Name"), rs.getDouble("Price"), rs.getInt("Stock_Quantity"));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (listProductsByPrice): " + e.getMessage());
        }
    }

    public void listProductsWithGST() {
        String sql = "SELECT P.Name, PCG.GST_Percentage, P.Category FROM Product_norm P "
                + "LEFT JOIN Product_Category_GST PCG ON P.Category = PCG.Category WHERE P.Is_Deleted = 0";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            System.out.println("\n--- Product GST Report ---");
            while (rs.next()) {
                System.out.printf("%-20s Category: %-15s GST: %.2f%%\n",
                        rs.getString("Name"), rs.getString("Category"), rs.getDouble("GST_Percentage"));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (listProductsWithGST): " + e.getMessage());
        }
    }

    public void displayTotalQuantitySold() {
        String sql = "SELECT Product_ID, SUM(Quantity) AS Total_Sold FROM Bill_Item_norm "
                + "GROUP BY Product_ID ORDER BY Total_Sold DESC";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            System.out.println("\n--- Total Quantity Sold Per Product ---");
            while (rs.next()) {
                System.out.printf("Product ID: %d, Total Sold: %d\n", rs.getInt("Product_ID"), rs.getInt("Total_Sold"));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (displayTotalQuantitySold): " + e.getMessage());
        }
    }

    public void findBestSalesDay() {
        String sql = "SELECT Bill_Date, SUM(Net_Amount) AS DailyRevenue FROM Bill_normal "
                + "GROUP BY Bill_Date ORDER BY DailyRevenue DESC LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                System.out.printf("Best Day: %s, Revenue: %.2f\n", rs.getDate("Bill_Date"), rs.getDouble("DailyRevenue"));
            } else {
                System.out.println("No sales data available.");
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (findBestSalesDay): " + e.getMessage());
        }
    }

    public void findLeastPopularCategory() {
        String sql = "SELECT P.Category, SUM(BI.Quantity) AS TotalQty FROM Bill_Item_norm BI "
                + "JOIN Product_norm P ON BI.Product_ID = P.Product_ID "
                + "GROUP BY P.Category ORDER BY TotalQty ASC LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                System.out.printf("Category: %s, Total Quantity Sold: %d\n", rs.getString("Category"), rs.getInt("TotalQty"));
            } else {
                System.out.println("No sales data available.");
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (findLeastPopularCategory): " + e.getMessage());
        }
    }

    public void findCustomersByProductCategory(String category) {
        String sql = "SELECT DISTINCT C.Name FROM Customer C "
                + "JOIN Bill_normal B ON C.Customer_ID = B.Customer_ID "
                + "JOIN Bill_Item_norm BI ON B.Bill_ID = BI.Bill_ID "
                + "JOIN Product_norm P ON BI.Product_ID = P.Product_ID WHERE P.Category = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, category);
            try (ResultSet rs = pstmt.executeQuery()) {
                System.out.printf("\n--- Customers who bought from '%s' ---\n", category);
                while (rs.next()) System.out.println("- " + rs.getString("Name"));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (findCustomersByProductCategory): " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------
    // PL/SQL calls
    // ---------------------------------------------------------------

    public double getBillDiscount(int billId) {
        String sql = "{ ? = call CalculateTotalDiscount(?) }";
        double discount = 0.0;
        try (Connection conn = DBConnection.getConnection();
             CallableStatement cstmt = conn.prepareCall(sql)) {
            cstmt.registerOutParameter(1, Types.DECIMAL);
            cstmt.setInt(2, billId);
            cstmt.execute();
            discount = cstmt.getDouble(1);
            System.out.printf("Total Discount for Bill ID %d is: %.2f\n", billId, discount);
        } catch (SQLException e) {
            System.err.println("PL/SQL Error (getBillDiscount): ensure the CalculateTotalDiscount FUNCTION exists. "
                    + e.getMessage());
        }
        return discount;
    }

    public void refillProductStock(int productId, int quantity) {
        String sql = "{CALL RefillStock(?, ?)}";
        try (Connection conn = DBConnection.getConnection();
             CallableStatement cstmt = conn.prepareCall(sql)) {
            cstmt.setInt(1, productId);
            cstmt.setInt(2, quantity);
            cstmt.execute();
            System.out.printf("Stock for Product ID %d refilled by %d units.\n", productId, quantity);
            logAudit("REFILL_STOCK", "Product ID " + productId + " +" + quantity + " units");
        } catch (SQLException e) {
            System.err.println("PL/SQL Error (refillProductStock): ensure the RefillStock PROCEDURE exists. "
                    + e.getMessage());
            AppLogger.error("refillProductStock failed", e);
        }
    }

    public void generateOrderListReport() {
        for (ReorderItem item : getSmartReorderModel()) {
            System.out.printf("[%s] %-20s stock=%-4d avg/day=%.2f days_left=%.1f suggested_order=%d\n",
                    item.urgency, item.name, item.currentStock, item.avgDailySales,
                    item.daysUntilStockout, item.suggestedOrder);
        }
    }

    // ---------------------------------------------------------------
    // Dashboard
    // ---------------------------------------------------------------

    public DashboardSummary getDashboardSummary() {
        int totalCustomers = 0, activeProducts = 0, lowStockAlerts = 0;
        double totalRevenue = 0.0;
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {

            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) AS c FROM Customer")) {
                if (rs.next()) totalCustomers = rs.getInt("c");
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) AS c FROM Product_norm WHERE Is_Deleted = 0")) {
                if (rs.next()) activeProducts = rs.getInt("c");
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COALESCE(SUM(Net_Amount), 0) AS r FROM Bill_normal")) {
                if (rs.next()) totalRevenue = rs.getDouble("r");
            }
            lowStockAlerts = getSmartReorderModel().size();

        } catch (SQLException e) {
            System.err.println("SQL Error (getDashboardSummary): " + e.getMessage());
            AppLogger.error("getDashboardSummary failed", e);
        }
        return new DashboardSummary(totalCustomers, activeProducts, totalRevenue, lowStockAlerts);
    }

    // ---------------------------------------------------------------
    // Business Intelligence
    // ---------------------------------------------------------------

    public List<ReorderItem> getSmartReorderModel() {
        List<ReorderItem> items = new ArrayList<>();
        String sql = "{CALL GenerateOrderList()}";
        try (Connection conn = DBConnection.getConnection();
             CallableStatement cstmt = conn.prepareCall(sql)) {
            boolean hasResults = cstmt.execute();
            if (hasResults) {
                try (ResultSet rs = cstmt.getResultSet()) {
                    while (rs.next()) {
                        items.add(new ReorderItem(
                                rs.getInt("Product_ID"),
                                rs.getString("Product_Name"),
                                rs.getInt("Current_Stock"),
                                rs.getDouble("Avg_Daily_Sales"),
                                rs.getDouble("Days_Until_Stockout"),
                                rs.getString("Urgency"),
                                rs.getInt("Suggested_Order")));
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("PL/SQL Error (getSmartReorderModel): ensure the GenerateOrderList PROCEDURE exists. "
                    + e.getMessage());
        }
        return items;
    }

    public List<CustomerSegment> getCustomerSegmentsModel() {
        List<CustomerSegment> segments = new ArrayList<>();
        String sql =
                "WITH rfm_base AS ( " +
                        "  SELECT c.Customer_ID, c.Name, " +
                        "         DATEDIFF((SELECT MAX(Bill_Date) FROM Bill_normal), MAX(b.Bill_Date)) AS RecencyDays, " +
                        "         COUNT(b.Bill_ID) AS Frequency, " +
                        "         SUM(b.Net_Amount) AS Monetary " +
                        "  FROM Customer c " +
                        "  JOIN Bill_normal b ON c.Customer_ID = b.Customer_ID " +
                        "  GROUP BY c.Customer_ID, c.Name " +
                        "), rfm_scored AS ( " +
                        "  SELECT *, " +
                        "         NTILE(4) OVER (ORDER BY RecencyDays ASC)  AS R_Score, " +
                        "         NTILE(4) OVER (ORDER BY Frequency DESC)   AS F_Score, " +
                        "         NTILE(4) OVER (ORDER BY Monetary DESC)    AS M_Score " +
                        "  FROM rfm_base " +
                        ") " +
                        "SELECT Customer_ID, Name, RecencyDays, Frequency, Monetary, " +
                        "  CASE " +
                        "    WHEN R_Score = 1 AND F_Score = 1 AND M_Score = 1 THEN 'Champion' " +
                        "    WHEN F_Score <= 2 AND M_Score <= 2 THEN 'Loyal' " +
                        "    WHEN R_Score >= 3 AND F_Score >= 3 THEN 'At Risk' " +
                        "    WHEN Frequency = 1 THEN 'New' " +
                        "    ELSE 'Needs Attention' " +
                        "  END AS Segment " +
                        "FROM rfm_scored " +
                        "ORDER BY Monetary DESC";

        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                segments.add(new CustomerSegment(
                        rs.getInt("Customer_ID"),
                        rs.getString("Name"),
                        rs.getInt("RecencyDays"),
                        rs.getInt("Frequency"),
                        rs.getDouble("Monetary"),
                        rs.getString("Segment")));
            }
        } catch (SQLException e) {
            System.err.println("SQL Error (getCustomerSegmentsModel): " + e.getMessage());
        }
        return segments;
    }

    // ---------------------------------------------------------------
    // Schema management (DDL / views / index / trigger setup)
    // ---------------------------------------------------------------

    public void createCustomerHistoryView() {
        String sql = "CREATE VIEW Customer_History_V AS SELECT C.Name, B.Bill_Date, B.Net_Amount "
                + "FROM Customer C JOIN Bill_normal B ON C.Customer_ID = B.Customer_ID";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("View 'Customer_History_V' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1050) {
                System.out.println("View 'Customer_History_V' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createCustomerHistoryView): " + e.getMessage());
            }
        }
    }

    public void createCustomerNameIndex() {
        String sql = "CREATE INDEX idx_customer_name ON Customer (Name)";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Index 'idx_customer_name' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1061) {
                System.out.println("Index 'idx_customer_name' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createCustomerNameIndex): " + e.getMessage());
            }
        }
    }

    public void dropCustomerHistoryView() {
        String sql = "DROP VIEW IF EXISTS Customer_History_V";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("View 'Customer_History_V' dropped successfully.");
        } catch (SQLException e) {
            System.err.println("SQL Error (dropCustomerHistoryView): " + e.getMessage());
        }
    }

    public void dropCustomerNameIndex() {
        String sql = "DROP INDEX idx_customer_name ON Customer";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Index 'idx_customer_name' dropped successfully from Customer table.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1091) {
                System.out.println("Index 'idx_customer_name' does not exist or has already been dropped.");
            } else {
                System.err.println("SQL Error (dropCustomerNameIndex): " + e.getMessage());
            }
        }
    }

    /** Changed: now matches the current PreventZeroQuantity trigger body, which also rejects
     *  a quantity greater than available stock (previously it only rejected Quantity <= 0). */
    public void createPreventZeroQuantityTrigger() {
        String sql = "CREATE TRIGGER PreventZeroQuantity BEFORE INSERT ON Bill_Item_norm "
                + "FOR EACH ROW BEGIN "
                + "DECLARE v_stock INT; "
                + "IF NEW.Quantity <= 0 THEN "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Quantity must be positive for a bill item!'; "
                + "END IF; "
                + "SELECT Stock_Quantity INTO v_stock FROM Product_norm WHERE Product_ID = NEW.Product_ID; "
                + "IF v_stock < NEW.Quantity THEN "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Insufficient stock for this product!'; "
                + "END IF; "
                + "END";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Trigger 'PreventZeroQuantity' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1359) {
                System.out.println("Trigger 'PreventZeroQuantity' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createPreventZeroQuantityTrigger): " + e.getMessage());
            }
        }
    }

    /** New: setup method for the BEFORE UPDATE twin of PreventZeroQuantity. This trigger did
     *  not exist before -- without it, increasing a line item's quantity (via the ON DUPLICATE
     *  KEY UPDATE path in addNewBillItem) had no stock-sufficiency check at all. */
    public void createPreventZeroQuantityOnUpdateTrigger() {
        String sql = "CREATE TRIGGER PreventZeroQuantityOnUpdate BEFORE UPDATE ON Bill_Item_norm "
                + "FOR EACH ROW BEGIN "
                + "DECLARE v_stock INT; "
                + "DECLARE v_delta INT; "
                + "IF NEW.Quantity <= 0 THEN "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Quantity must be positive for a bill item!'; "
                + "END IF; "
                + "SET v_delta = NEW.Quantity - OLD.Quantity; "
                + "IF v_delta > 0 THEN "
                + "SELECT Stock_Quantity INTO v_stock FROM Product_norm WHERE Product_ID = NEW.Product_ID; "
                + "IF v_stock < v_delta THEN "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Insufficient stock to increase quantity by that amount!'; "
                + "END IF; "
                + "END IF; "
                + "END";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Trigger 'PreventZeroQuantityOnUpdate' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1359) {
                System.out.println("Trigger 'PreventZeroQuantityOnUpdate' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createPreventZeroQuantityOnUpdateTrigger): " + e.getMessage());
            }
        }
    }

    /** Changed: now also calls RecalculateBillTotals so the parent bill's Total_Amount,
     *  GST_Amount, Discount_Amount and Net_Amount stay correct as items are added. Previously
     *  this trigger only decremented stock and left the bill header stale. */
    public void createAfterBillItemInsertTrigger() {
        String sql = "CREATE TRIGGER AfterBillItemInsert AFTER INSERT ON Bill_Item_norm "
                + "FOR EACH ROW BEGIN "
                + "UPDATE Product_norm SET Stock_Quantity = Stock_Quantity - NEW.Quantity "
                + "WHERE Product_ID = NEW.Product_ID; "
                + "CALL RecalculateBillTotals(NEW.Bill_ID); "
                + "END";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Trigger 'AfterBillItemInsert' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1359) {
                System.out.println("Trigger 'AfterBillItemInsert' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createAfterBillItemInsertTrigger): " + e.getMessage());
            }
        }
    }

    /** New: setup method for the AFTER UPDATE trigger. This trigger did not exist before --
     *  without it, changing a line item's quantity (e.g. via the ON DUPLICATE KEY UPDATE path)
     *  would not adjust stock or recompute the bill's totals at all. */
    public void createAfterBillItemUpdateTrigger() {
        String sql = "CREATE TRIGGER AfterBillItemUpdate AFTER UPDATE ON Bill_Item_norm "
                + "FOR EACH ROW BEGIN "
                + "UPDATE Product_norm SET Stock_Quantity = Stock_Quantity - (NEW.Quantity - OLD.Quantity) "
                + "WHERE Product_ID = NEW.Product_ID; "
                + "CALL RecalculateBillTotals(NEW.Bill_ID); "
                + "END";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Trigger 'AfterBillItemUpdate' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1359) {
                System.out.println("Trigger 'AfterBillItemUpdate' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createAfterBillItemUpdateTrigger): " + e.getMessage());
            }
        }
    }

    /** New: setup method for the AFTER DELETE trigger. This trigger did not exist before --
     *  there was no removeBillItem operation at all, so nothing restored stock or recomputed
     *  totals when a line item was taken off a bill. */
    public void createAfterBillItemDeleteTrigger() {
        String sql = "CREATE TRIGGER AfterBillItemDelete AFTER DELETE ON Bill_Item_norm "
                + "FOR EACH ROW BEGIN "
                + "UPDATE Product_norm SET Stock_Quantity = Stock_Quantity + OLD.Quantity "
                + "WHERE Product_ID = OLD.Product_ID; "
                + "CALL RecalculateBillTotals(OLD.Bill_ID); "
                + "END";
        try (Connection conn = DBConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            System.out.println("Trigger 'AfterBillItemDelete' created successfully.");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1359) {
                System.out.println("Trigger 'AfterBillItemDelete' already exists. Skipping.");
            } else {
                System.err.println("SQL Error (createAfterBillItemDeleteTrigger): " + e.getMessage());
            }
        }
    }
}