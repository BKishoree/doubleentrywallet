-- ============================================================================
-- SCRIPT: init_db.sql
-- SERVICE: account-service
-- ============================================================================
-- REAL PRODUCT SYSTEM DESIGN INSIGHT:
-- In PostgreSQL, the hierarchy is: Cluster -> Database -> Schema -> Table.
-- A database cannot live inside a schema (dle.accounts_db is invalid).
-- In microservice architecture, account-service owns its dedicated database 'accounts_db',
-- and all related domains (accounts, wallets, balances, geo) live under the 'dle' schema.
-- ============================================================================

-- Step 1: Create the microservice database
-- Run connected to the postgres maintenance database
CREATE DATABASE accounts_db;

-- Step 2: Connect to accounts_db (in psql CLI: \c accounts_db)
\c accounts_db;

-- Step 3: Enable pgcrypto for gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Step 4: Create the service schema 'dle' (Double Ledger Entry)
CREATE SCHEMA IF NOT EXISTS dle;

-- Step 5: Configure search path so queries reference dle schema by default
SET search_path TO dle, public;
