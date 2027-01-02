CREATE TABLE IF NOT EXISTS orders (
    id INT AUTO_INCREMENT PRIMARY KEY,
    item VARCHAR(100) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL
);

INSERT INTO orders (item, amount) VALUES
    ('Mechanical Keyboard', 129.99),
    ('27-inch Monitor', 349.50),
    ('USB-C Hub', 49.00);
