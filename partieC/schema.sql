-- TP3 Partie C : deux bases MySQL qui simulent deux répliques
-- Exécution : mysql -u root -p < schema.sql   (ou depuis l'outil Database d'IntelliJ / MySQL Workbench)

CREATE DATABASE IF NOT EXISTS replica_A;
CREATE DATABASE IF NOT EXISTS replica_B;

-- Table user_profile dans les deux répliques
CREATE TABLE IF NOT EXISTS replica_A.user_profile (
    id INT PRIMARY KEY,
    name VARCHAR(100),
    email VARCHAR(100),
    version INT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS replica_B.user_profile (
    id INT PRIMARY KEY,
    name VARCHAR(100),
    email VARCHAR(100),
    version INT DEFAULT 0
);

-- Donnée initiale dans les deux répliques
INSERT INTO replica_A.user_profile(id, name, email, version)
VALUES (1, 'Alice', 'alice@mail.com', 1)
ON DUPLICATE KEY UPDATE name = 'Alice', email = 'alice@mail.com', version = 1;

INSERT INTO replica_B.user_profile(id, name, email, version)
VALUES (1, 'Alice', 'alice@mail.com', 1)
ON DUPLICATE KEY UPDATE name = 'Alice', email = 'alice@mail.com', version = 1;
