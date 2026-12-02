package org.example.service;

@FunctionalInterface
public interface AlertNotifier {
    void notifyAdmins(String message);
}