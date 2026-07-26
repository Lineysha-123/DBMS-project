package mini_project;

import java.sql.SQLException;
import java.util.InputMismatchException;
import java.util.Scanner;

public class SupermarketBillingSystem {

    private final BillingDAO dao = new BillingDAO();
    private final Scanner scanner = new Scanner(System.in);

    public void start() {
        int choice = -1;
        System.out.println("--- Welcome to Supermarket Billing System ---");
        while (choice != 0) {
            displayMenu();
            try {
                choice = scanner.nextInt();
                scanner.nextLine();
                executeChoice(choice);
            } catch (InputMismatchException e) {
                System.err.println("Invalid input type. Please enter the number corresponding to your choice.");
                scanner.nextLine();
                choice = -1;
            } catch (ValidationUtils.ValidationException e) {
                System.err.println("Invalid input: " + e.getMessage());
                choice = -1;
            } catch (Exception e) {
                System.err.println("An unexpected application error occurred: " + e.getMessage());
                choice = -1;
            }
        }
        System.out.println("\nApplication shutting down. Goodbye!");
        scanner.close();
    }

    private void displayMenu() {
        System.out.println("\n=============================================");
        System.out.println(" SUPERMARKET APPLICATION MENU ");
        System.out.println("=============================================");
        System.out.println("--- 1. CORE DATA MANAGEMENT (CRUD) ---");
        System.out.println(" 1. Register New Customer (INSERT)");
        System.out.println(" 2. Display All Customers (SELECT)");
        System.out.println(" 3. Count Total Customers");
        System.out.println(" 4. Register New Product (INSERT)");
        System.out.println(" 5. Display Current Product Price");
        System.out.println(" 6. Update Product Price (UPDATE)");
        System.out.println(" 7. Remove a Product (soft delete)");
        System.out.println("\n--- 2. BILLING TRANSACTIONS & DETAILS ---");
        System.out.println(" 8. Create New Bill (INSERT, generates Bill ID)");
        System.out.println(" 9. Add Item to Bill (INSERT, runs stock trigger)");
        System.out.println(" 10. Remove Item from Bill (DELETE, runs stock trigger)");
        System.out.println(" 11. View Bill Items");
        System.out.println(" 12. Display Bill Header Details (READ)");
        System.out.println(" 13. Check Customer Name for a Bill (JOIN)");
        System.out.println(" 14. Find Bills Processed on Specific Date");
        System.out.println("\n--- 3. REPORTS & BUSINESS INTELLIGENCE ---");
        System.out.println(" 15. Calculate Total Revenue (AGGREGATE)");
        System.out.println(" 16. Top 5 Valued Customers");
        System.out.println(" 17. Find Best Sales Day");
        System.out.println(" 18. Least Popular Category");
        System.out.println(" 19. View Product GST Report (LEFT JOIN)");
        System.out.println(" 20. View Total Quantity Sold Per Product (GROUP BY)");
        System.out.println(" 21. Top 5 Products by Price");
        System.out.println(" 22. Customer Segmentation (RFM - Business Intelligence)");
        System.out.println(" 23. Smart Reorder Forecast (Business Intelligence)");
        System.out.println("\n--- 4. PL/SQL & ADVANCED FEATURES ---");
        System.out.println(" 24. Calculate Bill Discount (FUNCTION)");
        System.out.println(" 25. Refill Product Stock (PROCEDURE)");
        System.out.println(" 26. Find Customers by Category (3-WAY JOIN)");
        System.out.println("\n--- 5. SCHEMA MANAGEMENT (DDL, VIEWS, TRIGGERS) ---");
        System.out.println(" 27. Create Customer History View");
        System.out.println(" 28. Create Customer Name Index");
        System.out.println(" 29. Drop Customer History View");
        System.out.println(" 30. Drop Customer Name Index");
        System.out.println(" 31. Setup: Create Quantity-Check Trigger (Insert)");
        System.out.println(" 32. Setup: Create Quantity-Check Trigger (Update)");
        System.out.println(" 33. Setup: Create Stock-Update Trigger (Insert)");
        System.out.println(" 34. Setup: Create Stock-Update Trigger (Update)");
        System.out.println(" 35. Setup: Create Stock-Update Trigger (Delete)");
        System.out.println("\n--- 6. ACTIVITY LOG ---");
        System.out.println(" 36. View Recent Activity Log");
        System.out.println("---------------------------------------------");
        System.out.println(" 0. Exit");
        System.out.print("Enter your choice: ");
    }

    private void executeChoice(int choice) throws InputMismatchException, SQLException {
        switch (choice) {
            case 1: {
                System.out.print("Enter New Customer ID: ");
                int cId = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Customer ID");
                System.out.print("Enter Customer Name: ");
                String cName = scanner.nextLine();
                ValidationUtils.requireNonBlank(cName, "Customer Name");
                dao.addCustomer(cId, cName);
                break;
            }
            case 2:
                dao.displayAllCustomers();
                break;
            case 3:
                dao.countTotalCustomers();
                break;
            case 4: {
                System.out.print("Enter New Product ID: ");
                int newPid = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                System.out.print("Enter Product Name: ");
                String pName = scanner.nextLine();
                ValidationUtils.requireNonBlank(pName, "Product Name");
                System.out.print("Enter Category (must already exist, e.g. Dairy/Snacks/Electronics): ");
                String pCategory = scanner.nextLine();
                ValidationUtils.requireNonBlank(pCategory, "Category");
                System.out.print("Enter Price: ");
                double pPrice = ValidationUtils.requireNonNegativeDouble(scanner.nextLine(), "Price");
                System.out.print("Enter Initial Stock Quantity: ");
                int pStock = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Stock Quantity");
                dao.addProduct(newPid, pName, pCategory, pPrice, pStock);
                break;
            }
            case 5: {
                System.out.print("Enter Product ID to view price: ");
                int pidView = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                dao.displayCurrentProductPrice(pidView);
                break;
            }
            case 6: {
                System.out.print("Enter Product ID to update price: ");
                int pid2 = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                System.out.print("Enter New Price: ");
                double newPrice = ValidationUtils.requireNonNegativeDouble(scanner.nextLine(), "Price");
                dao.updateProductPrice(pid2, newPrice);
                break;
            }
            case 7: {
                System.out.print("Enter Product ID to remove: ");
                int pidDel = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                dao.deleteProduct(pidDel);
                break;
            }
            case 8: {
                System.out.print("Enter Customer ID for this bill: ");
                int billCustomerId = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Customer ID");
                System.out.print("Enter Bill Date (YYYY-MM-DD): ");
                String billDate = scanner.nextLine();
                ValidationUtils.requireValidDateFormat(billDate, "Bill Date");
                System.out.print("Enter Discount ID (or press Enter for none): ");
                String discountRaw = scanner.nextLine();
                Integer discountId = discountRaw.trim().isEmpty()
                        ? null
                        : ValidationUtils.requirePositiveInt(discountRaw, "Discount ID");
                dao.createBill(billCustomerId, billDate, discountId);
                break;
            }
            case 9: {
                System.out.print("Enter Bill ID (must exist): ");
                int bid1 = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Bill ID");
                System.out.print("Enter Product ID (must exist): ");
                int pid1 = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                System.out.print("Enter Quantity to add: ");
                int qty1 = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Quantity");
                dao.addNewBillItem(bid1, pid1, qty1);
                break;
            }
            case 10: {
                System.out.print("Enter Bill ID: ");
                int bidRemove = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Bill ID");
                System.out.print("Enter Product ID to remove from this bill: ");
                int pidRemove = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                dao.removeBillItem(bidRemove, pidRemove);
                break;
            }
            case 11: {
                System.out.print("Enter Bill ID: ");
                int bidView = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Bill ID");
                System.out.printf("\n--- Items on Bill %d ---\n", bidView);
                for (BillingDAO.BillItemRow item : dao.getBillItems(bidView)) {
                    System.out.printf("Product %d: %-20s Qty: %-4d Unit Price: %.2f Line Total: %.2f\n",
                            item.productId, item.productName, item.quantity, item.unitPrice, item.lineTotal);
                }
                break;
            }
            case 12: {
                System.out.print("Enter Bill ID: ");
                int bidDetails = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Bill ID");
                dao.displayBillDetails(bidDetails);
                break;
            }
            case 13: {
                System.out.print("Enter Bill ID: ");
                int bidCustomer = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Bill ID");
                dao.displayCustomerBillTotal(bidCustomer);
                break;
            }
            case 14: {
                System.out.print("Enter Date (YYYY-MM-DD): ");
                String findDate = scanner.nextLine();
                ValidationUtils.requireValidDateFormat(findDate, "Date");
                dao.findBillsByDate(findDate);
                break;
            }
            case 15: {
                System.out.print("Enter Start Date (YYYY-MM-DD): ");
                String startD = scanner.nextLine();
                ValidationUtils.requireValidDateFormat(startD, "Start Date");
                System.out.print("Enter End Date (YYYY-MM-DD): ");
                String endD = scanner.nextLine();
                ValidationUtils.requireValidDateFormat(endD, "End Date");
                dao.calculateTotalRevenue(startD, endD);
                break;
            }
            case 16:
                dao.findTopCustomers();
                break;
            case 17:
                dao.findBestSalesDay();
                break;
            case 18:
                dao.findLeastPopularCategory();
                break;
            case 19:
                dao.listProductsWithGST();
                break;
            case 20:
                dao.displayTotalQuantitySold();
                break;
            case 21:
                dao.listProductsByPrice();
                break;
            case 22:
                System.out.println("\n--- Customer Segments (RFM) ---");
                for (BillingDAO.CustomerSegment s : dao.getCustomerSegmentsModel()) {
                    System.out.printf("[%-15s] %-20s recency=%-4dd freq=%-3d spent=%.2f\n",
                            s.segment, s.name, s.recencyDays, s.frequency, s.monetary);
                }
                break;
            case 23:
                System.out.println("\n--- Smart Reorder Forecast ---");
                dao.generateOrderListReport();
                break;
            case 24: {
                System.out.print("Enter Bill ID: ");
                int bidDiscount = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Bill ID");
                dao.getBillDiscount(bidDiscount);
                break;
            }
            case 25: {
                System.out.print("Enter Product ID to refill: ");
                int pidRefill = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Product ID");
                System.out.print("Enter Quantity to add: ");
                int qtyRefill = ValidationUtils.requirePositiveInt(scanner.nextLine(), "Quantity");
                dao.refillProductStock(pidRefill, qtyRefill);
                break;
            }
            case 26: {
                System.out.print("Enter Product Category: ");
                String category = scanner.nextLine();
                ValidationUtils.requireNonBlank(category, "Category");
                dao.findCustomersByProductCategory(category);
                break;
            }
            case 27:
                dao.createCustomerHistoryView();
                break;
            case 28:
                dao.createCustomerNameIndex();
                break;
            case 29:
                dao.dropCustomerHistoryView();
                break;
            case 30:
                dao.dropCustomerNameIndex();
                break;
            case 31:
                dao.createPreventZeroQuantityTrigger();
                break;
            case 32:
                dao.createPreventZeroQuantityOnUpdateTrigger();
                break;
            case 33:
                dao.createAfterBillItemInsertTrigger();
                break;
            case 34:
                dao.createAfterBillItemUpdateTrigger();
                break;
            case 35:
                dao.createAfterBillItemDeleteTrigger();
                break;
            case 36:
                System.out.println("\n--- Recent Activity ---");
                for (BillingDAO.AuditEntry entry : dao.getRecentAuditLog(20)) {
                    System.out.printf("[%s] %-16s %s\n", entry.timestamp, entry.action, entry.details);
                }
                break;
            case 0:
                break;
            default:
                System.out.println("Invalid choice. Please select a valid option.");
        }
    }

    public static void main(String[] args) {
        new SupermarketBillingSystem().start();
    }
}