package mini_project;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.PatternSyntaxException;

/**
 * Swing front-end for the Supermarket Billing System.
 *
 * All database calls run on a SwingWorker background thread so the UI
 * never freezes while a query runs; validation failures and SQL errors
 * both surface as dialogs, never as raw stack traces on screen.
 */
public class SupermarketGUI extends JFrame {

    private final BillingDAO dao = new BillingDAO();

    // Dashboard tab
    private StatCardPanel customersCard;
    private StatCardPanel productsCard;
    private StatCardPanel revenueCard;
    private StatCardPanel alertsCard;

    // Customers tab
    private DefaultTableModel customerTableModel;

    // Products tab
    private DefaultTableModel productTableModel;

    // Billing tab -- promoted to a field so createBill's success handler can
    // prefill it with the newly generated Bill ID.
    private JTextField addItemBillIdField;

    // Business Intelligence tab
    private DefaultTableModel segmentTableModel;
    private BarChartPanel segmentChart;
    private DefaultTableModel reorderTableModel;

    // Activity Log tab
    private DefaultTableModel auditTableModel;

    // Every DAO call prints straight to System.out (that's how the console
    // app consumes it too), so this single redirected area is shared by
    // every tab that shows textual DAO output. Redirecting System.out
    // separately per tab would just overwrite the previous redirect, since
    // System.out is process-global.
    private final JTextArea consoleOutput = new JTextArea(8, 80);

    public SupermarketGUI() {
        super("Supermarket Billing System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        consoleOutput.setEditable(false);
        consoleOutput.setFont(UIConstants.FONT_MONO);
        PrintStreamToTextArea.redirectSystemOutTemporarily(consoleOutput);

        setJMenuBar(buildMenuBar());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Dashboard", buildDashboardTab());
        tabs.addTab("Customers", buildCustomersTab());
        tabs.addTab("Products", buildProductsTab());
        tabs.addTab("Billing", buildBillingTab());
        tabs.addTab("Reports", buildReportsTab());
        tabs.addTab("Business Intelligence", buildBusinessIntelligenceTab());
        tabs.addTab("Activity Log", buildActivityLogTab());
        tabs.addTab("Admin / Setup", buildAdminTab());

        JScrollPane consoleScroll = new JScrollPane(consoleOutput);
        consoleScroll.setBorder(BorderFactory.createTitledBorder("Console Output"));
        consoleScroll.setPreferredSize(new Dimension(1100, 160));

        add(tabs, BorderLayout.CENTER);
        add(consoleScroll, BorderLayout.SOUTH);

        SwingUtilities.invokeLater(this::loadDashboard);
    }

    // -----------------------------------------------------------
    // Menu bar
    // -----------------------------------------------------------
    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(e -> dispose());
        fileMenu.add(exitItem);

        JMenu helpMenu = new JMenu("Help");
        JMenuItem aboutItem = new JMenuItem("About");
        aboutItem.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Supermarket Billing System\nJava (JDBC + Swing) + MySQL\n\n"
                        + "RFM customer segmentation and demand-driven reorder\n"
                        + "forecasting, on top of a normalized billing schema.",
                "About", JOptionPane.INFORMATION_MESSAGE));
        helpMenu.add(aboutItem);

        menuBar.add(fileMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    // -----------------------------------------------------------
    // Dashboard tab
    // -----------------------------------------------------------
    private JPanel buildDashboardTab() {
        JPanel panel = new JPanel(new BorderLayout(UIConstants.PADDING, UIConstants.PADDING));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel cards = new JPanel(new GridLayout(1, 4, 16, 16));
        customersCard = new StatCardPanel("Total Customers", UIConstants.COLOR_PRIMARY);
        productsCard = new StatCardPanel("Active Products", UIConstants.COLOR_PRIMARY);
        revenueCard = new StatCardPanel("Total Revenue", UIConstants.COLOR_SUCCESS);
        alertsCard = new StatCardPanel("Reorder Alerts", UIConstants.COLOR_WARNING);
        cards.add(customersCard);
        cards.add(productsCard);
        cards.add(revenueCard);
        cards.add(alertsCard);

        JButton refreshButton = new JButton("Refresh Dashboard");
        refreshButton.addActionListener(e -> loadDashboard());

        JPanel top = new JPanel(new BorderLayout());
        JLabel heading = new JLabel("At a Glance");
        heading.setFont(UIConstants.FONT_HEADING);
        top.add(heading, BorderLayout.WEST);
        top.add(refreshButton, BorderLayout.EAST);

        panel.add(top, BorderLayout.NORTH);
        panel.add(cards, BorderLayout.CENTER);
        return panel;
    }

    private void loadDashboard() {
        runInBackgroundWithResult(dao::getDashboardSummary, summary -> {
            customersCard.setValue(String.valueOf(summary.totalCustomers));
            productsCard.setValue(String.valueOf(summary.activeProducts));
            revenueCard.setValue(String.format("%.0f", summary.totalRevenue));
            alertsCard.setValue(String.valueOf(summary.lowStockAlerts));
        });
    }

    // -----------------------------------------------------------
    // Customers tab
    // -----------------------------------------------------------
    private JPanel buildCustomersTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        customerTableModel = new DefaultTableModel(new Object[]{"Customer ID", "Name"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(customerTableModel);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(customerTableModel);
        table.setRowSorter(sorter);
        table.setAutoCreateRowSorter(false);

        JTextField searchField = new JTextField(16);
        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                applyFilter(sorter, searchField.getText());
            }
        });

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchPanel.add(new JLabel("Search by name:"));
        searchPanel.add(searchField);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(searchPanel, BorderLayout.NORTH);
        centerPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(centerPanel, BorderLayout.CENTER);

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JTextField idField = new JTextField(6);
        JTextField nameField = new JTextField(14);
        JButton addButton = new JButton("Add Customer");
        JButton refreshButton = new JButton("Refresh");

        addButton.addActionListener(e -> {
            try {
                int id = ValidationUtils.requirePositiveInt(idField.getText(), "Customer ID");
                String name = nameField.getText().trim();
                ValidationUtils.requireNonBlank(name, "Customer Name");
                runInBackground(() -> dao.addCustomer(id, name), () -> {
                    loadCustomers();
                    loadDashboard();
                    idField.setText("");
                    nameField.setText("");
                });
            } catch (ValidationUtils.ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
            }
        });
        refreshButton.addActionListener(e -> loadCustomers());

        form.add(new JLabel("ID:"));
        form.add(idField);
        form.add(new JLabel("Name:"));
        form.add(nameField);
        form.add(addButton);
        form.add(refreshButton);
        panel.add(form, BorderLayout.SOUTH);

        SwingUtilities.invokeLater(this::loadCustomers);
        return panel;
    }

    private void loadCustomers() {
        runInBackgroundWithResult(dao::getAllCustomers, customers -> {
            customerTableModel.setRowCount(0);
            for (Customer c : customers) {
                customerTableModel.addRow(new Object[]{c.getCustomerId(), c.getName()});
            }
        });
    }

    // -----------------------------------------------------------
    // Products tab
    // -----------------------------------------------------------
    private JPanel buildProductsTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        productTableModel = new DefaultTableModel(
                new Object[]{"Product ID", "Name", "Category", "Price", "Stock"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(productTableModel);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(productTableModel);
        table.setRowSorter(sorter);

        JTextField searchField = new JTextField(16);
        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                applyFilter(sorter, searchField.getText());
            }
        });

        JButton exportButton = new JButton("Export to CSV");
        exportButton.addActionListener(e -> exportTableToCsv(productTableModel, "products.csv"));

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchPanel.add(new JLabel("Search by name/category:"));
        searchPanel.add(searchField);
        searchPanel.add(exportButton);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(searchPanel, BorderLayout.NORTH);
        centerPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(centerPanel, BorderLayout.CENTER);

        JPanel addPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JTextField newIdField = new JTextField(5);
        JTextField newNameField = new JTextField(12);
        JTextField newCategoryField = new JTextField(10);
        JTextField newPriceField = new JTextField(6);
        JTextField newStockField = new JTextField(5);
        JButton addProductButton = new JButton("Add New Product");
        addProductButton.addActionListener(e -> {
            try {
                int newId = ValidationUtils.requirePositiveInt(newIdField.getText(), "Product ID");
                String newName = newNameField.getText().trim();
                ValidationUtils.requireNonBlank(newName, "Product Name");
                String newCategory = newCategoryField.getText().trim();
                ValidationUtils.requireNonBlank(newCategory, "Category");
                double newPriceVal = ValidationUtils.requireNonNegativeDouble(newPriceField.getText(), "Price");
                int newStock = ValidationUtils.requirePositiveInt(newStockField.getText(), "Stock Quantity");
                runInBackgroundWithResult(
                        () -> dao.addProduct(newId, newName, newCategory, newPriceVal, newStock),
                        result -> {
                            if (result.success) {
                                JOptionPane.showMessageDialog(this, result.message,
                                        "Product Added", JOptionPane.INFORMATION_MESSAGE);
                                newIdField.setText("");
                                newNameField.setText("");
                                newCategoryField.setText("");
                                newPriceField.setText("");
                                newStockField.setText("");
                            } else {
                                JOptionPane.showMessageDialog(this, result.message,
                                        "Could Not Add Product", JOptionPane.ERROR_MESSAGE);
                            }
                            loadProducts();
                            loadDashboard();
                        });
            } catch (ValidationUtils.ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
            }
        });
        addPanel.add(new JLabel("New Product -- ID:"));
        addPanel.add(newIdField);
        addPanel.add(new JLabel("Name:"));
        addPanel.add(newNameField);
        addPanel.add(new JLabel("Category (must exist):"));
        addPanel.add(newCategoryField);
        addPanel.add(new JLabel("Price:"));
        addPanel.add(newPriceField);
        addPanel.add(new JLabel("Stock:"));
        addPanel.add(newStockField);
        addPanel.add(addProductButton);

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JTextField pidField = new JTextField(5);
        JTextField valueField = new JTextField(8);
        JButton priceButton = new JButton("Update Price");
        JButton refillButton = new JButton("Refill Stock");
        JButton deleteButton = new JButton("Remove Product");
        JButton refreshButton = new JButton("Refresh");

        priceButton.addActionListener(e -> withProductAndValue(pidField, valueField, "Price", (pid, value) -> dao.updateProductPrice(pid, value)));
        refillButton.addActionListener(e -> withProductAndValue(pidField, valueField, "Quantity",
                (pid, value) -> dao.refillProductStock(pid, (int) value)));

        deleteButton.addActionListener(e -> {
            try {
                int pid = ValidationUtils.requirePositiveInt(pidField.getText(), "Product ID");
                int confirm = JOptionPane.showConfirmDialog(this,
                        "Remove Product ID " + pid + " from the active catalog?\n"
                                + "It will be hidden from listings but its sales history is kept.",
                        "Confirm Removal", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (confirm == JOptionPane.YES_OPTION) {
                    runInBackground(() -> dao.deleteProduct(pid), () -> {
                        loadProducts();
                        loadDashboard();
                    });
                }
            } catch (ValidationUtils.ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
            }
        });
        refreshButton.addActionListener(e -> loadProducts());

        form.add(new JLabel("Product ID:"));
        form.add(pidField);
        form.add(new JLabel("Value (price / qty):"));
        form.add(valueField);
        form.add(priceButton);
        form.add(refillButton);
        form.add(deleteButton);
        form.add(refreshButton);

        JPanel southStack = new JPanel();
        southStack.setLayout(new BoxLayout(southStack, BoxLayout.Y_AXIS));
        southStack.add(addPanel);
        southStack.add(form);
        panel.add(southStack, BorderLayout.SOUTH);

        SwingUtilities.invokeLater(this::loadProducts);
        return panel;
    }

    private interface ProductAction {
        void run(int productId, double value);
    }

    private void withProductAndValue(JTextField pidField, JTextField valueField, String valueLabel, ProductAction action) {
        try {
            int pid = ValidationUtils.requirePositiveInt(pidField.getText(), "Product ID");
            double value = ValidationUtils.requireNonNegativeDouble(valueField.getText(), valueLabel);
            runInBackground(() -> action.run(pid, value), () -> {
                loadProducts();
                loadDashboard();
            });
        } catch (ValidationUtils.ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadProducts() {
        runInBackgroundWithResult(dao::getAllProducts, products -> {
            productTableModel.setRowCount(0);
            for (Product p : products) {
                productTableModel.addRow(new Object[]{
                        p.getProductId(), p.getName(), p.getCategory(), p.getPrice(), p.getStockQuantity()});
            }
        });
    }

    // -----------------------------------------------------------
    // Billing tab
    // -----------------------------------------------------------
    private JPanel buildBillingTab() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // --- Create New Bill (new: previously there was no way to create a
        // Bill_normal row at all, only append items to pre-seeded bills) ---
        JPanel createBillPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        createBillPanel.setBorder(BorderFactory.createTitledBorder("Create New Bill"));
        JTextField newBillCustomerIdField = new JTextField(5);
        JTextField newBillDateField = new JTextField(10);
        JTextField newBillDiscountIdField = new JTextField(5);
        JButton createBillButton = new JButton("Create Bill");
        createBillButton.addActionListener(e -> {
            try {
                int customerId = ValidationUtils.requirePositiveInt(newBillCustomerIdField.getText(), "Customer ID");
                String billDate = newBillDateField.getText().trim();
                ValidationUtils.requireValidDateFormat(billDate, "Bill Date");
                String discountRaw = newBillDiscountIdField.getText().trim();
                Integer discountId = discountRaw.isEmpty()
                        ? null
                        : ValidationUtils.requirePositiveInt(discountRaw, "Discount ID");
                runInBackgroundWithResult(
                        () -> dao.createBill(customerId, billDate, discountId),
                        billId -> {
                            if (billId != null) {
                                JOptionPane.showMessageDialog(this, "New Bill ID: " + billId,
                                        "Bill Created", JOptionPane.INFORMATION_MESSAGE);
                                addItemBillIdField.setText(String.valueOf(billId));
                                newBillCustomerIdField.setText("");
                                newBillDateField.setText("");
                                newBillDiscountIdField.setText("");
                            }
                            loadDashboard();
                        });
            } catch (ValidationUtils.ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
            }
        });
        createBillPanel.add(new JLabel("Customer ID:"));
        createBillPanel.add(newBillCustomerIdField);
        createBillPanel.add(new JLabel("Date (YYYY-MM-DD):"));
        createBillPanel.add(newBillDateField);
        createBillPanel.add(new JLabel("Discount ID (optional):"));
        createBillPanel.add(newBillDiscountIdField);
        createBillPanel.add(createBillButton);

        // --- Add Item to Bill (existing) ---
        JPanel addItemPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addItemPanel.setBorder(BorderFactory.createTitledBorder("Add Item to Bill"));
        addItemBillIdField = new JTextField(5);
        JTextField productIdField = new JTextField(5);
        JTextField qtyField = new JTextField(5);
        JButton addItemButton = new JButton("Add Item to Bill");
        addItemButton.addActionListener(e -> {
            try {
                int billId = ValidationUtils.requirePositiveInt(addItemBillIdField.getText(), "Bill ID");
                int productId = ValidationUtils.requirePositiveInt(productIdField.getText(), "Product ID");
                int qty = ValidationUtils.requirePositiveInt(qtyField.getText(), "Quantity");
                runInBackground(() -> dao.addNewBillItem(billId, productId, qty), this::loadDashboard);
            } catch (ValidationUtils.ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
            }
        });
        addItemPanel.add(new JLabel("Bill ID:"));
        addItemPanel.add(addItemBillIdField);
        addItemPanel.add(new JLabel("Product ID:"));
        addItemPanel.add(productIdField);
        addItemPanel.add(new JLabel("Qty:"));
        addItemPanel.add(qtyField);
        addItemPanel.add(addItemButton);

        // --- Remove Item from Bill (new: previously there was no way to
        // remove a line item from a bill at all) ---
        JPanel removeItemPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        removeItemPanel.setBorder(BorderFactory.createTitledBorder("Remove Item from Bill"));
        JTextField removeBillIdField = new JTextField(5);
        JTextField removeProductIdField = new JTextField(5);
        JButton removeItemButton = new JButton("Remove Item");
        removeItemButton.addActionListener(e -> {
            try {
                int billId = ValidationUtils.requirePositiveInt(removeBillIdField.getText(), "Bill ID");
                int productId = ValidationUtils.requirePositiveInt(removeProductIdField.getText(), "Product ID");
                runInBackground(() -> dao.removeBillItem(billId, productId), this::loadDashboard);
            } catch (ValidationUtils.ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
            }
        });
        removeItemPanel.add(new JLabel("Bill ID:"));
        removeItemPanel.add(removeBillIdField);
        removeItemPanel.add(new JLabel("Product ID:"));
        removeItemPanel.add(removeProductIdField);
        removeItemPanel.add(removeItemButton);

        // --- Lookup (existing Details / Discount, plus new View Items) ---
        JPanel lookupPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        lookupPanel.setBorder(BorderFactory.createTitledBorder("Lookup"));
        JTextField lookupBillId = new JTextField(5);
        JButton detailsButton = new JButton("Bill Details");
        JButton discountButton = new JButton("Bill Discount");
        JButton viewItemsButton = new JButton("View Items");
        detailsButton.addActionListener(e -> withBillId(lookupBillId, dao::displayBillDetails));
        discountButton.addActionListener(e -> withBillId(lookupBillId, dao::getBillDiscount));
        viewItemsButton.addActionListener(e -> withBillId(lookupBillId, this::printBillItems));
        lookupPanel.add(new JLabel("Bill ID:"));
        lookupPanel.add(lookupBillId);
        lookupPanel.add(detailsButton);
        lookupPanel.add(discountButton);
        lookupPanel.add(viewItemsButton);

        panel.add(createBillPanel);
        panel.add(addItemPanel);
        panel.add(removeItemPanel);
        panel.add(lookupPanel);
        panel.add(new JLabel("Results appear in the Console Output panel at the bottom of the window."));
        return panel;
    }

    /** New: prints a bill's line items to the console panel, the same way every other DAO
     *  report does. Previously there was no way to see a bill's contents below the header. */
    private void printBillItems(int billId) {
        List<BillingDAO.BillItemRow> items = dao.getBillItems(billId);
        System.out.printf("\n--- Items on Bill %d ---\n", billId);
        if (items.isEmpty()) {
            System.out.println("No items found for this bill.");
        }
        for (BillingDAO.BillItemRow item : items) {
            System.out.printf("Product %d: %-20s Qty: %-4d Unit Price: %.2f Line Total: %.2f\n",
                    item.productId, item.productName, item.quantity, item.unitPrice, item.lineTotal);
        }
    }

    private void withBillId(JTextField field, java.util.function.IntConsumer action) {
        try {
            int billId = ValidationUtils.requirePositiveInt(field.getText(), "Bill ID");
            runInBackground(() -> action.accept(billId), () -> {});
        } catch (ValidationUtils.ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Input", JOptionPane.ERROR_MESSAGE);
        }
    }

    // -----------------------------------------------------------
    // Reports tab
    // -----------------------------------------------------------
    private JPanel buildReportsTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.add(new JLabel("Results appear in the Console Output panel at the bottom of the window."), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(0, 2, 6, 6));
        addReportButton(buttons, "Top 5 Customers", dao::findTopCustomers);
        addReportButton(buttons, "Top 5 Products by Price", dao::listProductsByPrice);
        addReportButton(buttons, "Product GST Report", dao::listProductsWithGST);
        addReportButton(buttons, "Quantity Sold Per Product", dao::displayTotalQuantitySold);
        addReportButton(buttons, "Best Sales Day", dao::findBestSalesDay);
        addReportButton(buttons, "Least Popular Category", dao::findLeastPopularCategory);
        addReportButton(buttons, "Reorder / Low Stock List", dao::generateOrderListReport);
        panel.add(buttons, BorderLayout.EAST);
        return panel;
    }

    private void addReportButton(JPanel panel, String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(e -> runInBackground(action, () -> {}));
        panel.add(button);
    }

    // -----------------------------------------------------------
    // Business Intelligence tab
    // -----------------------------------------------------------
    private JPanel buildBusinessIntelligenceTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        JTabbedPane inner = new JTabbedPane();

        // --- Customer segmentation ---
        JPanel segPanel = new JPanel(new BorderLayout(8, 8));
        segmentTableModel = new DefaultTableModel(
                new Object[]{"Customer", "Recency (days)", "Frequency", "Spent", "Segment"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable segTable = new JTable(segmentTableModel);
        segTable.setRowSorter(new TableRowSorter<>(segmentTableModel));
        segmentChart = new BarChartPanel();
        segmentChart.setPreferredSize(new Dimension(400, 250));

        JSplitPane segSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(segTable), segmentChart);
        segSplit.setResizeWeight(0.6);
        segPanel.add(segSplit, BorderLayout.CENTER);

        JPanel segButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton runSegButton = new JButton("Run Customer Segmentation (RFM)");
        runSegButton.addActionListener(e -> runInBackgroundWithResult(dao::getCustomerSegmentsModel, this::showSegments));
        JButton exportSegButton = new JButton("Export to CSV");
        exportSegButton.addActionListener(e -> exportTableToCsv(segmentTableModel, "customer_segments.csv"));
        segButtons.add(runSegButton);
        segButtons.add(exportSegButton);
        segPanel.add(segButtons, BorderLayout.NORTH);
        inner.addTab("Customer Segments (RFM)", segPanel);

        // --- Smart reorder forecast ---
        JPanel reorderPanel = new JPanel(new BorderLayout(8, 8));
        reorderTableModel = new DefaultTableModel(
                new Object[]{"Product", "Stock", "Avg Daily Sales", "Days Until Stockout", "Urgency", "Suggested Order"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable reorderTable = new JTable(reorderTableModel);
        reorderTable.setRowSorter(new TableRowSorter<>(reorderTableModel));
        reorderPanel.add(new JScrollPane(reorderTable), BorderLayout.CENTER);

        JPanel reorderButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton runReorderButton = new JButton("Run Smart Reorder Forecast");
        runReorderButton.addActionListener(e -> runInBackgroundWithResult(dao::getSmartReorderModel, this::showReorder));
        JButton exportReorderButton = new JButton("Export to CSV");
        exportReorderButton.addActionListener(e -> exportTableToCsv(reorderTableModel, "reorder_forecast.csv"));
        reorderButtons.add(runReorderButton);
        reorderButtons.add(exportReorderButton);
        reorderPanel.add(reorderButtons, BorderLayout.NORTH);
        inner.addTab("Smart Reorder Forecast", reorderPanel);

        panel.add(inner, BorderLayout.CENTER);
        return panel;
    }

    private void showSegments(List<BillingDAO.CustomerSegment> segments) {
        segmentTableModel.setRowCount(0);
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (BillingDAO.CustomerSegment s : segments) {
            segmentTableModel.addRow(new Object[]{s.name, s.recencyDays, s.frequency, s.monetary, s.segment});
            counts.merge(s.segment, 1, Integer::sum);
        }
        segmentChart.setData(counts, "Customers per Segment");
    }

    private void showReorder(List<BillingDAO.ReorderItem> items) {
        reorderTableModel.setRowCount(0);
        for (BillingDAO.ReorderItem item : items) {
            reorderTableModel.addRow(new Object[]{
                    item.name, item.currentStock, String.format("%.2f", item.avgDailySales),
                    String.format("%.1f", item.daysUntilStockout), item.urgency, item.suggestedOrder});
        }
    }

    // -----------------------------------------------------------
    // Activity Log tab
    // -----------------------------------------------------------
    private JPanel buildActivityLogTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        auditTableModel = new DefaultTableModel(new Object[]{"Action", "Details", "When"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(auditTableModel);
        table.setRowSorter(new TableRowSorter<>(auditTableModel));
        panel.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(e -> loadAuditLog());
        JButton exportButton = new JButton("Export to CSV");
        exportButton.addActionListener(e -> exportTableToCsv(auditTableModel, "activity_log.csv"));
        buttons.add(refreshButton);
        buttons.add(exportButton);
        panel.add(buttons, BorderLayout.NORTH);

        SwingUtilities.invokeLater(this::loadAuditLog);
        return panel;
    }

    private void loadAuditLog() {
        runInBackgroundWithResult(() -> dao.getRecentAuditLog(100), entries -> {
            auditTableModel.setRowCount(0);
            for (BillingDAO.AuditEntry entry : entries) {
                auditTableModel.addRow(new Object[]{entry.action, entry.details, entry.timestamp});
            }
        });
    }

    // -----------------------------------------------------------
    // Admin / Setup tab
    // -----------------------------------------------------------
    private JPanel buildAdminTab() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        panel.add(labeledButton("Create Quantity-Check Trigger, Insert (PreventZeroQuantity)",
                dao::createPreventZeroQuantityTrigger));
        panel.add(labeledButton("Create Quantity-Check Trigger, Update (PreventZeroQuantityOnUpdate)",
                dao::createPreventZeroQuantityOnUpdateTrigger));
        panel.add(labeledButton("Create Stock-Update Trigger, Insert (AfterBillItemInsert)",
                dao::createAfterBillItemInsertTrigger));
        panel.add(labeledButton("Create Stock-Update Trigger, Update (AfterBillItemUpdate)",
                dao::createAfterBillItemUpdateTrigger));
        panel.add(labeledButton("Create Stock-Update Trigger, Delete (AfterBillItemDelete)",
                dao::createAfterBillItemDeleteTrigger));
        panel.add(labeledButton("Create Customer History View", dao::createCustomerHistoryView));
        panel.add(labeledButton("Create Customer Name Index", dao::createCustomerNameIndex));
        panel.add(labeledButton("Drop Customer History View", dao::dropCustomerHistoryView));
        panel.add(labeledButton("Drop Customer Name Index", dao::dropCustomerNameIndex));
        panel.add(new JLabel("Results appear in the Console Output panel at the bottom of the window."));
        return panel;
    }

    private JButton labeledButton(String label, Runnable action) {
        JButton button = new JButton(label);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(e -> runInBackground(action, () -> {}));
        return button;
    }

    // -----------------------------------------------------------
    // Shared helpers: search/filter, CSV export
    // -----------------------------------------------------------

    private void applyFilter(TableRowSorter<DefaultTableModel> sorter, String text) {
        if (text == null || text.isBlank()) {
            sorter.setRowFilter(null);
            return;
        }
        try {
            sorter.setRowFilter(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text)));
        } catch (PatternSyntaxException ignored) {
            // Shouldn't happen since the text is quoted, but never let a filter crash the UI.
        }
    }

    private void exportTableToCsv(DefaultTableModel model, String suggestedName) {
        if (model.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Nothing to export yet -- load or run the report first.",
                    "Export to CSV", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(suggestedName));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                CsvExportUtil.export(model, chooser.getSelectedFile());
                JOptionPane.showMessageDialog(this, "Exported to " + chooser.getSelectedFile().getName(),
                        "Export Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Could not export: " + ex.getMessage(),
                        "Export Failed", JOptionPane.ERROR_MESSAGE);
                AppLogger.error("CSV export failed", ex);
            }
        }
    }

    // -----------------------------------------------------------
    // Background execution helpers
    // -----------------------------------------------------------

    private void runInBackground(Runnable dbCall, Runnable onDone) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    dbCall.run();
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() ->
                            JOptionPane.showMessageDialog(SupermarketGUI.this, ex.getMessage(),
                                    "Database Error", JOptionPane.ERROR_MESSAGE));
                }
                return null;
            }
            @Override
            protected void done() {
                onDone.run();
            }
        }.execute();
    }

    private <T> void runInBackgroundWithResult(java.util.function.Supplier<T> dbCall, java.util.function.Consumer<T> onDone) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                try {
                    return dbCall.get();
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() ->
                            JOptionPane.showMessageDialog(SupermarketGUI.this, ex.getMessage(),
                                    "Database Error", JOptionPane.ERROR_MESSAGE));
                    return null;
                }
            }
            @Override
            protected void done() {
                try {
                    T result = get();
                    if (result != null) onDone.accept(result);
                } catch (Exception ignored) {
                }
            }
        }.execute();
    }

    public static void main(String[] args) {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception e) {
            // Fall back to the platform default look and feel silently -- this is cosmetic only.
        }
        SwingUtilities.invokeLater(() -> new SupermarketGUI().setVisible(true));
    }
}