package com.clicklocal.vvn.data

import io.ktor.client.engine.okhttp.OkHttp

fun makeHttpVvnDataSource(baseUrl: String, environment: String, visitorId: String?): HttpVvnDataSource =
    HttpVvnDataSource(makeHttpClient(OkHttp), baseUrl, { visitorId }, environment, "android")
