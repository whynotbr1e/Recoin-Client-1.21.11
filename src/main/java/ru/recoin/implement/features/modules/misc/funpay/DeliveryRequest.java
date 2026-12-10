package ru.recoin.implement.features.modules.misc.funpay;

record DeliveryRequest(String id, String nickname, long total, DeliverySettings settings, long expiresAt) {}
