-- ============================================================
-- Supermarket Billing System - schema.sql
-- Normalized schema with sample data, triggers, a function,
-- procedures, a view and an index.
--
-- Run with:
--   mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS mini_project"
--   mysql -u root -p mini_project < sql/schema.sql
-- ============================================================

-- ---------- Clean slate (safe to re-run) ----------
DROP VIEW IF EXISTS Customer_History_V;

DROP TRIGGER IF EXISTS PreventZeroQuantity;
DROP TRIGGER IF EXISTS PreventZeroQuantityOnUpdate;
DROP TRIGGER IF EXISTS AfterBillItemInsert;
DROP TRIGGER IF EXISTS AfterBillItemUpdate;
DROP TRIGGER IF EXISTS AfterBillItemDelete;

DROP PROCEDURE IF EXISTS RecalculateBillTotals;
DROP PROCEDURE IF EXISTS CreateBill;
DROP PROCEDURE IF EXISTS RefillStock;
DROP PROCEDURE IF EXISTS GenerateOrderList;

DROP FUNCTION IF EXISTS CalculateTotalDiscount;

DROP TABLE IF EXISTS Audit_Log;
DROP TABLE IF EXISTS Bill_Item_norm;
DROP TABLE IF EXISTS Bill_normal;
DROP TABLE IF EXISTS Discount_norm;
DROP TABLE IF EXISTS Product_norm;
DROP TABLE IF EXISTS Product_Category_GST;
DROP TABLE IF EXISTS Customer_Phone;
DROP TABLE IF EXISTS Customer;
DROP TABLE IF EXISTS GST_Report;

-- ============================================================
-- CORE TABLES  (matches the ERD's strong entities)
-- ============================================================

CREATE TABLE Customer (
    Customer_ID INT PRIMARY KEY,
    Name        VARCHAR(100) NOT NULL
);

-- Customer.Phone was multi-valued in the ERD -> its own 1NF table
CREATE TABLE Customer_Phone (
    Customer_ID INT,
    Phone       VARCHAR(15),
    PRIMARY KEY (Customer_ID, Phone),
    FOREIGN KEY (Customer_ID) REFERENCES Customer(Customer_ID) ON DELETE CASCADE
);

CREATE TABLE Product_Category_GST (
    Category       VARCHAR(50) PRIMARY KEY,
    GST_Percentage DECIMAL(5,2) NOT NULL
);

CREATE TABLE Product_norm (
    Product_ID     INT PRIMARY KEY,
    Name           VARCHAR(100) NOT NULL,
    Category       VARCHAR(50),
    Price          DECIMAL(10,2) NOT NULL,
    Stock_Quantity INT NOT NULL DEFAULT 0,
    Is_Deleted     TINYINT(1) NOT NULL DEFAULT 0,
    FOREIGN KEY (Category) REFERENCES Product_Category_GST(Category),
    CONSTRAINT chk_product_price_nonneg CHECK (Price >= 0),
    CONSTRAINT chk_product_stock_nonneg CHECK (Stock_Quantity >= 0)
);

-- Single, real Discount entity (the original report split this into
-- Discount_norm + Discount_Info keyed on Description, which is not a
-- valid candidate key -- two discounts can share a description).
CREATE TABLE Discount_norm (
    Discount_ID    INT PRIMARY KEY,
    Description    VARCHAR(100) NOT NULL,
    Discount_Type  ENUM('Percentage','Fixed') NOT NULL,
    Discount_Value DECIMAL(10,2) NOT NULL
);

-- Bill_ID is now AUTO_INCREMENT so the app can create brand-new bills
-- (previously there was no way to generate a fresh Bill_ID at all).
-- MySQL still honours the explicit IDs used by the seed data below and
-- advances the counter past them automatically.
CREATE TABLE Bill_normal (
    Bill_ID          INT AUTO_INCREMENT PRIMARY KEY,
    Customer_ID      INT NOT NULL,
    Bill_Date        DATE NOT NULL,
    Total_Amount     DECIMAL(10,2) NOT NULL DEFAULT 0,
    GST_Amount       DECIMAL(10,2) NOT NULL DEFAULT 0,
    Discount_ID      INT NULL,
    Discount_Amount  DECIMAL(10,2) NOT NULL DEFAULT 0,
    Net_Amount       DECIMAL(10,2) NOT NULL DEFAULT 0,
    FOREIGN KEY (Customer_ID) REFERENCES Customer(Customer_ID),
    FOREIGN KEY (Discount_ID) REFERENCES Discount_norm(Discount_ID)
);

-- Bill_Item is the weak entity from the ERD: composite PK,
-- total participation in both Bill and Product relationships.
CREATE TABLE Bill_Item_norm (
    Bill_ID    INT,
    Product_ID INT,
    Quantity   INT NOT NULL,
    PRIMARY KEY (Bill_ID, Product_ID),
    FOREIGN KEY (Bill_ID)    REFERENCES Bill_normal(Bill_ID) ON DELETE CASCADE,
    FOREIGN KEY (Product_ID) REFERENCES Product_norm(Product_ID)
);

CREATE TABLE GST_Report (
    Report_ID            INT PRIMARY KEY,
    Start_Date           DATE,
    End_Date             DATE,
    Total_GST_Collected  DECIMAL(10,2)
);

-- Real audit trail. Every mutating action in BillingDAO records a
-- row here (who/what/when) instead of the app having no history at all.
CREATE TABLE Audit_Log (
    Log_ID      INT AUTO_INCREMENT PRIMARY KEY,
    Action      VARCHAR(50)  NOT NULL,
    Details     VARCHAR(255) NOT NULL,
    Created_At  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- SAMPLE DATA
-- Bill dates are spread across ~10 weeks and amounts vary
-- deliberately so the RFM segmentation and reorder-forecast
-- reports (BillingDAO) have something meaningful to show.
-- These INSERTs run BEFORE the triggers below are created, so the
-- hand-computed totals and post-sale stock figures here are exactly
-- what they were originally -- the triggers only apply to bills
-- created through the application from this point forward.
-- ============================================================

INSERT INTO Customer (Customer_ID, Name) VALUES
 (1, 'Ravi Sharma'), (2, 'Priya Mehta'), (3, 'Amit Desai'),
 (4, 'Sneha Kulkarni'), (5, 'Arjun Verma'), (6, 'Ishita Rao'),
 (7, 'Karan Joshi'), (8, 'Meera Nair');

INSERT INTO Customer_Phone (Customer_ID, Phone) VALUES
 (1, '9876543210'), (1, '9345678901'),
 (2, '9123456789'), (3, '9988776655'),
 (4, '9090909090'), (5, '9812345678'),
 (6, '9765432109'), (7, '9654321098'), (8, '9543210987');

INSERT INTO Product_Category_GST (Category, GST_Percentage) VALUES
 ('Electronics', 18.00), ('Furniture', 12.00), ('Dairy', 5.00),
 ('Snacks', 12.00), ('Beverages', 12.00), ('Stationery', 18.00),
 ('Cleaning', 18.00), ('Fruits', 0.00);

INSERT INTO Product_norm (Product_ID, Name, Category, Price, Stock_Quantity) VALUES
 (101, 'Samsung Galaxy M14', 'Electronics', 12999.00, 40),
 (102, 'HP Pavilion Laptop', 'Electronics', 58999.00, 15),
 (103, 'Wooden Dining Table', 'Furniture', 14999.00, 8),
 (104, 'Milk (1L)', 'Dairy', 55.00, 400),
 (105, 'Potato Chips', 'Snacks', 20.00, 8),   -- deliberately low: demonstrates the reorder-forecast trigger below
 (106, 'Cola (2L)', 'Beverages', 90.00, 250),
 (107, 'Pen Set', 'Stationery', 75.00, 150),
 (108, 'Detergent (1kg)', 'Cleaning', 150.00, 90),
 (109, 'Apple (1kg)', 'Fruits', 120.00, 60),
 (110, 'Earphones', 'Electronics', 499.00, 30);

INSERT INTO Discount_norm (Discount_ID, Description, Discount_Type, Discount_Value) VALUES
 (201, 'Festive Offer',   'Percentage', 10.00),
 (202, 'Clearance Sale',  'Fixed',      500.00),
 (203, 'New Customer',    'Percentage', 5.00),
 (204, 'Bulk Purchase',   'Fixed',      1000.00),
 (205, 'Loyalty Bonus',   'Percentage', 7.50);

-- Bills: several per customer, spread over ~70 days, so RFM
-- (Recency / Frequency / Monetary) and reorder-velocity queries
-- have real variation to work with.
INSERT INTO Bill_normal (Bill_ID, Customer_ID, Bill_Date, Total_Amount, GST_Amount, Discount_ID, Discount_Amount, Net_Amount) VALUES
 (301, 1, '2025-05-01', 12999.00, 2339.82, 201, 500.00,  14838.82),
 (302, 2, '2025-05-02', 58999.00, 10619.82, NULL, 1000.00, 68618.82),
 (303, 3, '2025-05-03', 14999.00, 1799.88, NULL,   0.00,  16798.88),
 (304, 4, '2025-05-04',   999.00,   49.95, 203,  50.00,   998.95),
 (305, 5, '2025-05-05',  4999.00,  599.88, 205, 250.00,  5348.88),
 (306, 1, '2025-05-20',   225.00,   27.00, NULL,   0.00,   252.00),
 (307, 2, '2025-06-10',    75.00,    9.00, NULL,   0.00,    84.00),
 (308, 3, '2025-06-15',  1500.00,  180.00, NULL,   0.00,  1680.00),
 (309, 6, '2025-06-20',   499.00,   89.82, NULL,   0.00,   588.82),
 (310, 7, '2025-06-25',  8500.00, 1020.00, 204, 1000.00, 8520.00),
 (311, 1, '2025-07-01',   150.00,   18.00, NULL,   0.00,   168.00),
 (312, 8, '2025-07-05',   240.00,   28.80, NULL,   0.00,   268.80),
 (313, 4, '2025-07-10',   999.00,   49.95, NULL,   0.00,  1048.95),
 (314, 1, '2025-07-15',   300.00,   36.00, NULL,   0.00,   336.00),
 (315, 6, '2025-07-18',   150.00,   18.00, NULL,   0.00,   168.00);

INSERT INTO Bill_Item_norm (Bill_ID, Product_ID, Quantity) VALUES
 (301, 101, 1),
 (302, 102, 1),
 (303, 103, 1),
 (304, 110, 1),
 (305, 109, 5),
 (306, 105, 10), (306, 106, 1),
 (307, 105, 3),
 (308, 108, 10),
 (309, 110, 1),
 (310, 103, 1),
 (311, 107, 2),
 (312, 105, 12),
 (313, 110, 2),
 (314, 106, 3), (314, 104, 4),
 (315, 105, 5);

INSERT INTO GST_Report (Report_ID, Start_Date, End_Date, Total_GST_Collected) VALUES
 (401, '2025-05-01', '2025-05-31', 15109.35),
 (402, '2025-06-01', '2025-06-30',  1471.65),
 (403, '2025-07-01', '2025-07-31',  3250.43);

-- ============================================================
-- HELPER PROCEDURE (must exist before the triggers that CALL it)
-- ============================================================

-- Recomputes a bill's Total_Amount, GST_Amount, Discount_Amount and
-- Net_Amount from its current line items. Called by every
-- Bill_Item_norm trigger below so the header always matches the
-- detail lines -- this did not exist before, so totals used to go
-- stale the moment an item was added to a bill.
DELIMITER //
CREATE PROCEDURE RecalculateBillTotals(IN p_bill_id INT)
BEGIN
    DECLARE v_total DECIMAL(10,2) DEFAULT 0;
    DECLARE v_gst DECIMAL(10,2) DEFAULT 0;
    DECLARE v_discount_id INT DEFAULT NULL;
    DECLARE v_discount_type VARCHAR(20);
    DECLARE v_discount_value DECIMAL(10,2);
    DECLARE v_discount_amount DECIMAL(10,2) DEFAULT 0;

    SELECT COALESCE(SUM(bi.Quantity * p.Price), 0),
           COALESCE(SUM(bi.Quantity * p.Price * COALESCE(pcg.GST_Percentage, 0) / 100), 0)
      INTO v_total, v_gst
      FROM Bill_Item_norm bi
      JOIN Product_norm p ON bi.Product_ID = p.Product_ID
      LEFT JOIN Product_Category_GST pcg ON p.Category = pcg.Category
      WHERE bi.Bill_ID = p_bill_id;

    SELECT Discount_ID INTO v_discount_id FROM Bill_normal WHERE Bill_ID = p_bill_id;

    IF v_discount_id IS NOT NULL THEN
        SELECT Discount_Type, Discount_Value INTO v_discount_type, v_discount_value
          FROM Discount_norm WHERE Discount_ID = v_discount_id;

        IF v_discount_type = 'Percentage' THEN
            SET v_discount_amount = v_total * v_discount_value / 100;
        ELSE
            SET v_discount_amount = LEAST(v_discount_value, v_total);
        END IF;
    END IF;

    UPDATE Bill_normal
       SET Total_Amount    = v_total,
           GST_Amount      = v_gst,
           Discount_Amount = v_discount_amount,
           Net_Amount      = v_total + v_gst - v_discount_amount
     WHERE Bill_ID = p_bill_id;
END//
DELIMITER ;

-- ============================================================
-- TRIGGERS
-- ============================================================

DELIMITER //

-- Guards against nonsense data AND against overselling stock.
-- (Previously only checked Quantity <= 0; stock sufficiency was not
-- checked anywhere in the schema.)
CREATE TRIGGER PreventZeroQuantity
BEFORE INSERT ON Bill_Item_norm
FOR EACH ROW
BEGIN
    DECLARE v_stock INT;

    IF NEW.Quantity <= 0 THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Quantity must be positive for a bill item!';
    END IF;

    SELECT Stock_Quantity INTO v_stock FROM Product_norm WHERE Product_ID = NEW.Product_ID;
    IF v_stock < NEW.Quantity THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Insufficient stock for this product!';
    END IF;
END//

-- Same guard for the UPDATE path (buying more of a product already on
-- the bill increases its quantity instead of failing on the composite
-- PK -- see BillingDAO.addNewBillItem).
CREATE TRIGGER PreventZeroQuantityOnUpdate
BEFORE UPDATE ON Bill_Item_norm
FOR EACH ROW
BEGIN
    DECLARE v_stock INT;
    DECLARE v_delta INT;

    IF NEW.Quantity <= 0 THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Quantity must be positive for a bill item!';
    END IF;

    SET v_delta = NEW.Quantity - OLD.Quantity;
    IF v_delta > 0 THEN
        SELECT Stock_Quantity INTO v_stock FROM Product_norm WHERE Product_ID = NEW.Product_ID;
        IF v_stock < v_delta THEN
            SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Insufficient stock to increase quantity by that amount!';
        END IF;
    END IF;
END//

-- Decrements stock and recomputes the parent bill's totals.
CREATE TRIGGER AfterBillItemInsert
AFTER INSERT ON Bill_Item_norm
FOR EACH ROW
BEGIN
    UPDATE Product_norm
       SET Stock_Quantity = Stock_Quantity - NEW.Quantity
     WHERE Product_ID = NEW.Product_ID;

    CALL RecalculateBillTotals(NEW.Bill_ID);
END//

-- New: keeps stock and bill totals correct when a line item's
-- quantity changes (this trigger did not exist before at all).
CREATE TRIGGER AfterBillItemUpdate
AFTER UPDATE ON Bill_Item_norm
FOR EACH ROW
BEGIN
    UPDATE Product_norm
       SET Stock_Quantity = Stock_Quantity - (NEW.Quantity - OLD.Quantity)
     WHERE Product_ID = NEW.Product_ID;

    CALL RecalculateBillTotals(NEW.Bill_ID);
END//

-- New: restores stock and recomputes totals when a line item is
-- removed from a bill (this trigger did not exist before at all).
CREATE TRIGGER AfterBillItemDelete
AFTER DELETE ON Bill_Item_norm
FOR EACH ROW
BEGIN
    UPDATE Product_norm
       SET Stock_Quantity = Stock_Quantity + OLD.Quantity
     WHERE Product_ID = OLD.Product_ID;

    CALL RecalculateBillTotals(OLD.Bill_ID);
END//

DELIMITER ;

-- ============================================================
-- FUNCTION
-- ============================================================

DELIMITER //
CREATE FUNCTION CalculateTotalDiscount(p_bill_id INT)
RETURNS DECIMAL(10,2)
READS SQL DATA
DETERMINISTIC
BEGIN
    DECLARE v_discount DECIMAL(10,2);
    SELECT COALESCE(Discount_Amount, 0.00) INTO v_discount
    FROM Bill_normal WHERE Bill_ID = p_bill_id;
    RETURN v_discount;
END//
DELIMITER ;

-- ============================================================
-- PROCEDURES
-- ============================================================

DELIMITER //
CREATE PROCEDURE RefillStock(IN p_product_id INT, IN p_qty INT)
BEGIN
    IF p_qty > 0 THEN
        UPDATE Product_norm
        SET Stock_Quantity = Stock_Quantity + p_qty
        WHERE Product_ID = p_product_id;
    END IF;
END//
DELIMITER ;

-- New: opens a brand-new bill and hands back its generated Bill_ID.
-- Previously there was no way to create a Bill_normal row at all --
-- the app could only add items to the 15 pre-seeded bills.
DELIMITER //
CREATE PROCEDURE CreateBill(
    IN  p_customer_id INT,
    IN  p_bill_date   DATE,
    IN  p_discount_id INT,
    OUT p_bill_id      INT
)
BEGIN
    INSERT INTO Bill_normal (Customer_ID, Bill_Date, Total_Amount, GST_Amount, Discount_ID, Discount_Amount, Net_Amount)
    VALUES (p_customer_id, p_bill_date, 0, 0, p_discount_id, 0, 0);

    SET p_bill_id = LAST_INSERT_ID();
END//
DELIMITER ;

-- Smart, demand-driven reorder list. Replaces the original flat
-- "Stock_Quantity <= 50" rule with an actual sales-velocity based
-- forecast: days-until-stockout per product, labeled by urgency.
DELIMITER //
CREATE PROCEDURE GenerateOrderList()
BEGIN
    DECLARE done INT DEFAULT FALSE;
    DECLARE v_product_id INT;
    DECLARE v_name VARCHAR(100);
    DECLARE v_stock INT;
    DECLARE v_total_sold INT;
    DECLARE v_window_days INT;
    DECLARE v_avg_daily DECIMAL(10,4);
    DECLARE v_days_left DECIMAL(10,2);
    DECLARE v_status VARCHAR(20);

    DECLARE product_cursor CURSOR FOR
        SELECT Product_ID, Name, Stock_Quantity FROM Product_norm WHERE Is_Deleted = 0;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = TRUE;

    SELECT GREATEST(DATEDIFF(MAX(Bill_Date), MIN(Bill_Date)), 1)
      INTO v_window_days
      FROM Bill_normal;

    DROP TEMPORARY TABLE IF EXISTS OrderListReport;
    CREATE TEMPORARY TABLE OrderListReport (
        Product_ID          INT,
        Product_Name        VARCHAR(100),
        Current_Stock       INT,
        Avg_Daily_Sales      DECIMAL(10,2),
        Days_Until_Stockout DECIMAL(10,2),
        Urgency             VARCHAR(20),
        Suggested_Order     INT
    );

    OPEN product_cursor;
    read_loop: LOOP
        FETCH product_cursor INTO v_product_id, v_name, v_stock;
        IF done THEN
            LEAVE read_loop;
        END IF;

        SELECT COALESCE(SUM(bi.Quantity), 0) INTO v_total_sold
        FROM Bill_Item_norm bi
        WHERE bi.Product_ID = v_product_id;

        SET v_avg_daily = v_total_sold / v_window_days;

        IF v_avg_daily = 0 THEN
            SET v_days_left = 9999;
            SET v_status = 'OK';
        ELSE
            SET v_days_left = v_stock / v_avg_daily;
            IF v_days_left <= 7 THEN
                SET v_status = 'CRITICAL';
            ELSEIF v_days_left <= 21 THEN
                SET v_status = 'Reorder Soon';
            ELSE
                SET v_status = 'OK';
            END IF;
        END IF;

        IF v_status <> 'OK' THEN
            INSERT INTO OrderListReport VALUES (
                v_product_id, v_name, v_stock, v_avg_daily, v_days_left,
                v_status, GREATEST(CEIL(v_avg_daily * 30 - v_stock), 0)
            );
        END IF;
    END LOOP;
    CLOSE product_cursor;

    SELECT * FROM OrderListReport ORDER BY Days_Until_Stockout ASC;
    DROP TEMPORARY TABLE IF EXISTS OrderListReport;
END//
DELIMITER ;

-- ============================================================
-- VIEW + INDEX
-- ============================================================

CREATE VIEW Customer_History_V AS
SELECT c.Name, b.Bill_Date, b.Net_Amount
FROM Customer c
JOIN Bill_normal b ON c.Customer_ID = b.Customer_ID;

CREATE INDEX idx_customer_name ON Customer (Name);