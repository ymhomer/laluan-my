package com.laluan.my

import java.net.URI

fun main() {
    val digest="sha256:"+"ab".repeat(32)
    fun build(version:String, code:Int, pre:Boolean=true, hash:String=digest) =
        releaseAsset("v$version",pre,"LaluanMY-v$version-build$code.apk",100,hash,"2026-12-28","")
    val current="0.9.1-alpha.3"
    val patch=build(current,32)!!
    check(recommended(listOf(patch),current,31)==patch)
    check(recommended(listOf(patch),current,32)==null)
    val alpha=build("0.9.1-alpha.4",32)!!
    val upgrade=build("0.9.2-alpha.1",33)!!
    check(recommended(listOf(alpha,upgrade),alpha.name,32)==upgrade)
    check(recommended(listOf(alpha,upgrade),upgrade.name,33)==null)
    val beta=build("0.9.1-beta.1",33)!!
    val rc=build("0.9.1-rc.1",34)!!
    val stable=build("0.9.1",35,false)!!
    val future=build("0.9.2-alpha.1",36)!!
    val all=listOf(alpha,stable,rc,beta,future)
    check(recommended(listOf(alpha),current,31)==alpha)
    check(recommended(listOf(alpha,future),current,31)==future)
    check(recommended(listOf(alpha,beta,future),current,31)==beta)
    check(recommended(listOf(rc,beta,future),beta.name,33)==rc)
    check(recommended(all,current,31)==stable)
    check(recommended(all,stable.name,35)==null)
    check(recommended(listOf(future),beta.name,33)==null)
    check(recommended(listOf(alpha),current,32)==null)
    check(recommended(listOf(build("0.9.0",55,false)!!),current,31)==null)
    check(recommended(listOf(build("0.9.1-alpha.2",55)!!),current,31)==null)
    check(recommended(listOf(build("0.10.0-beta.1",55)!!),current,31)?.build==55)
    check(recommended(all,"unreleased",0)==null)
    check(build(current,32,false)==null && build("0.9.1",31)==null)
    check(build(current,32,hash="sha256:abcd")==null)
    check(build("0.9.1-dev.2",32)==null)
    check(releaseAsset("v$current",true,alpha.filename,123,digest,"","")==null)
    check(releaseAsset("v"+alpha.name,true,alpha.filename,MAX_APK+1,digest,"","")==null)
    check(trustedDownload(URI(alpha.url)))
    check(trustedDownload(URI("https://release-assets.githubusercontent.com/test?token=test")))
    for(url in listOf("http://github.com","https://github.com.example.com","https://example.com@github.com","https://github.com:8080"))
        check(!trustedDownload(URI(url)))
    check(resumeOffset(200,null,14,100)==0L)
    check(resumeOffset(206,"bytes 14-99/100",14,100)==14L)
    for(range in listOf(null,"bytes 13-99/100","bytes 14-98/100","bytes 14-99/200"))
        check(runCatching{resumeOffset(206,range,14,100)}.isFailure)
    check(runCatching{resumeOffset(404,null,14,100)}.isFailure)
    println("PASS: Alpha through stable promotion, release filtering, redirect hosts and download resume")
}
