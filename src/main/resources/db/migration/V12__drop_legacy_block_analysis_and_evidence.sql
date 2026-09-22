-- V12: Drop legacy block_analysis, block_axis_assessment, and block_evidence tables.
-- Production code and Python pipeline now use block_detail_snapshot and block_customer_evidence.

DROP TABLE IF EXISTS block_axis_assessment;
DROP TABLE IF EXISTS block_analysis;
DROP TABLE IF EXISTS block_evidence;
