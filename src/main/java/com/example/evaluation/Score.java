package com.example.evaluation;

/**
 * @param comment why it failed, or the reason the judge gives
 */
record Score(String name, boolean passed, String comment) {
}
