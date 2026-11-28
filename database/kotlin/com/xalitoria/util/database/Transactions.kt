package com.xalitoria.util.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction

/** Runs [statement] in a suspending transaction on this database, on [Dispatchers.IO]; a transaction started inside it joins it. */
suspend fun <T> Database.inTransaction(statement: suspend JdbcTransaction.() -> T): T =
    withContext(Dispatchers.IO) { suspendTransaction(db = this@inTransaction, statement = statement) }
