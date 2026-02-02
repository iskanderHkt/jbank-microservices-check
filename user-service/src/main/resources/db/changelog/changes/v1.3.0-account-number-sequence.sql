--liquibase formatted sql
--changeset ademity:1.3.0-account-number-sequence

CREATE SEQUENCE account_number_seq START WITH 1 INCREMENT BY 1;