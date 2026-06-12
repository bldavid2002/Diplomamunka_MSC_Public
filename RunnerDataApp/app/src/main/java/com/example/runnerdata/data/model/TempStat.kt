package com.example.runnerdata.data.model

import org.bson.codecs.pojo.annotations.BsonId

data class TempStat (
    @BsonId
    var _id: Int? = null,
    var avgSpeed: Double = 0.0,
    var count: Int = 0

){
    constructor(): this(null, 0.0,0)
}
