package com.beloboki.dao;

import com.beloboki.model.Payment;
import com.beloboki.model.PaymentStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentDAO extends MongoRepository<Payment, String> {
}
