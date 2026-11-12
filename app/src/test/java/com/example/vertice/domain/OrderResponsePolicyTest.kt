package com.example.vertice.domain

import com.example.vertice.domain.model.OrderStatus
import com.example.vertice.domain.usecase.OrderResponsePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class OrderResponsePolicyTest {
    @Test fun pendingAcceptsEitherResponse() {
        for (response in listOf(OrderStatus.DONE, OrderStatus.NOT_NEEDED)) {
            assertEquals(response, OrderResponsePolicy.respond(OrderStatus.PENDING, response))
        }
    }
    @Test fun terminalResponseIsIdempotentEvenWithConflictingTap() {
        for (current in listOf(OrderStatus.DONE, OrderStatus.NOT_NEEDED)) {
            for (response in listOf(OrderStatus.DONE, OrderStatus.NOT_NEEDED)) {
                assertEquals(current, OrderResponsePolicy.respond(current, response))
            }
        }
    }
    @Test(expected = IllegalArgumentException::class) fun pendingIsNotAnAnswer() {
        OrderResponsePolicy.respond(OrderStatus.PENDING, OrderStatus.PENDING)
    }
}
