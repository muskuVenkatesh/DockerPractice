CREATE TABLE IF NOT EXISTS team (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    role VARCHAR(100) NOT NULL
);

INSERT INTO team (name, role) VALUES
    ('Alice', 'Platform Engineer'),
    ('Bob', 'Backend Developer'),
    ('Priya', 'SRE Lead');
