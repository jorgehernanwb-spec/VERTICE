package com.example.vertice.domain.repository

import com.example.vertice.domain.model.*

interface OverviewRepository { suspend fun read(): AppSnapshot }
interface PermissionStatus { fun read(): DevicePermissions }
