package com.laluan.my

import java.io.IOException
import java.util.concurrent.CancellationException

fun main(){
    val next=releaseAsset("v0.9.3-alpha.2",true,"LaluanMY-v0.9.3-alpha.2-build37.apk",100,
        "sha256:"+"ab".repeat(32),"2026-12-30","")!!
    repeat(100){
        checkCatalogueResponse(200,"0")
        check(recommended(listOf(next),"0.9.3-alpha.1",36)==next)
        val candidate=recommended(listOf(next),next.name,37)
        val status=checkResult(null,candidate!=null)
        check(candidate==null)
        cleanupUpdates { if(it%2==1)throw SecurityException() else throw IOException() }
        check(status=="Up to date")
    }
    for(code in listOf(403,429,408,503,404)){
        val failure=runCatching{checkCatalogueResponse(code,"0")}.exceptionOrNull() as Exception
        check(retryCheck(failure)==(code==408 || code==503))
        check(checkResult(failure,false).contains("limit")== (code==403 || code==429))
    }
    check(!retryCheck(javax.net.ssl.SSLException("test")))
    check(retryCheck(java.net.SocketTimeoutException()))
    check(runCatching{checkResult(CancellationException(),false)}.exceptionOrNull() is CancellationException)
    check(runCatching{cleanupUpdates{throw CancellationException()}}.exceptionOrNull() is CancellationException)
    println("PASS: 36 to 37, no self-update, repeated checks, cleanup, rate limit, retry and cancellation")
}
