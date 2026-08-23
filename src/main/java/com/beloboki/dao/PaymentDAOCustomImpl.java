package com.beloboki.dao;

import com.beloboki.model.Payment;
import com.beloboki.model.PaymentStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
@Slf4j
public class PaymentDAOCustomImpl implements PaymentDAOCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public List<Payment> findByCriteria(Long userId, Long orderId, PaymentStatus status) {
        List<Criteria> orCriterias = new ArrayList<>();
        if (userId != null) {
            orCriterias.add(Criteria.where("user_id").is(userId));
        }
        if (orderId != null) {
            orCriterias.add(Criteria.where("order_id").is(orderId));
        }
        if (status != null) {
            orCriterias.add(Criteria.where("status").is(status.name()));
        }

        Query query = new Query();
        if (!orCriterias.isEmpty()) {
            query.addCriteria(new Criteria().orOperator(orCriterias.toArray(new Criteria[0])));
        }
        return mongoTemplate.find(query, Payment.class);
    }

    @Override
    public BigDecimal getTotalSumByUserIdAndDateRange(
            Long userId, LocalDateTime startDate, LocalDateTime endDate) {
        Criteria criteria = Criteria.where("user_id").is(userId);
        if (startDate != null && endDate != null) {
            criteria = criteria.and("timestamp").gte(startDate).lte(endDate);
        } else if (startDate != null) {
            criteria = criteria.and("timestamp").gte(startDate);
        } else if (endDate != null) {
            criteria = criteria.and("timestamp").lte(endDate);
        }

        Aggregation aggregation =
                Aggregation.newAggregation(
                        Aggregation.match(criteria),
                        Aggregation.group().sum("payment_amount").as("total"));

        AggregationResults<Document> results =
                mongoTemplate.aggregate(aggregation, "payments", Document.class);
        Document resultDoc = results.getUniqueMappedResult();
        return extractBigDecimal(resultDoc);
    }

    @Override
    public BigDecimal getTotalSumByDateRange(
            LocalDateTime startDate, LocalDateTime endDate) {
        List<org.springframework.data.mongodb.core.aggregation.AggregationOperation> operations = new ArrayList<>();
        if (startDate != null && endDate != null) {
            operations.add(Aggregation.match(Criteria.where("timestamp").gte(startDate).lte(endDate)));
        } else if (startDate != null) {
            operations.add(Aggregation.match(Criteria.where("timestamp").gte(startDate)));
        } else if (endDate != null) {
            operations.add(Aggregation.match(Criteria.where("timestamp").lte(endDate)));
        }

        operations.add(Aggregation.group().sum("payment_amount").as("total"));

        Aggregation aggregation = Aggregation.newAggregation(operations);
        AggregationResults<Document> results =
                mongoTemplate.aggregate(aggregation, "payments", Document.class);
        Document resultDoc = results.getUniqueMappedResult();
        return extractBigDecimal(resultDoc);
    }

    private BigDecimal extractBigDecimal(Document resultDoc) {
        if (resultDoc != null && resultDoc.get("total") != null) {
            Object totalVal = resultDoc.get("total");
            if (totalVal instanceof Decimal128 decimal128) {
                return decimal128.bigDecimalValue();
            } else if (totalVal instanceof Number number) {
                return BigDecimal.valueOf(number.doubleValue());
            } else {
                return new BigDecimal(totalVal.toString());
            }
        }
        return BigDecimal.ZERO;
    }
}
