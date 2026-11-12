package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.OrderStatus

object OrderResponsePolicy {
    fun respond(current: OrderStatus, response: OrderStatus): OrderStatus {
        require(response != OrderStatus.PENDING) { "Selecciona una respuesta válida." }
        return if (current == OrderStatus.PENDING) response else current
    }
}
