package com.antigravity.ffsend.data.local

/**
 * All 20 public Send instances from timvisee/send-instances (with real observed limits & defaults).
 */
object PublicInstancesSeed {
    private const val GIB = 1024L * 1024L * 1024L
    private const val MIB = 1024L * 1024L
    private const val DAY = 86_400L

    val instances: List<SendInstanceEntity> = listOf(
        SendInstanceEntity(
            url = "https://send.vis.ee",
            name = "send.vis.ee (Domyślna - Tim Visée)",
            country = "NL",
            maxFileSizeBytes = (2.5 * GIB).toLong(),
            maxExpireSeconds = 3 * DAY,
            maxDownloads = 20,
            downloadCountsCsv = "1,2,3,5,10,20",
            expireTimesCsv = "300,3600,86400,259200",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY,
            notes = "Oficjalna domyślna instancja autora ffsend (Tim Visée)"
        ),
        SendInstanceEntity(
            url = "https://send.mni.li",
            name = "send.mni.li",
            country = "NL",
            maxFileSizeBytes = 8 * GIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 25,
            downloadCountsCsv = "1,2,3,5,10,15,20,25",
            expireTimesCsv = "3600,10800,21600,86400,172800,259200,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = 3600L
        ),
        SendInstanceEntity(
            url = "https://send.monks.tools",
            name = "send.monks.tools",
            country = "US",
            maxFileSizeBytes = 5 * GIB,
            maxExpireSeconds = 31 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,5,10,25,50,100",
            expireTimesCsv = "300,3600,86400,604800,2678400",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.artemislena.eu",
            name = "send.artemislena.eu",
            country = "DE",
            maxFileSizeBytes = (2.5 * GIB).toLong(),
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,4,5,20,50,100",
            expireTimesCsv = "3600,86400,172800,345600,604800",
            defaultDownloads = 3,
            defaultExpireSeconds = 345600L
        ),
        SendInstanceEntity(
            url = "https://fileupload.ggc-project.de",
            name = "fileupload.ggc-project.de",
            country = "DE",
            maxFileSizeBytes = (2.5 * GIB).toLong(),
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,4,5,20,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://drop.chapril.org",
            name = "drop.chapril.org",
            country = "DE",
            maxFileSizeBytes = 858_993_459L,
            maxExpireSeconds = 5 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,4,5,20,50,100",
            expireTimesCsv = "300,3600,86400,172800,432000",
            defaultDownloads = 100,
            defaultExpireSeconds = 172800L
        ),
        SendInstanceEntity(
            url = "https://send.jeugdhulp.be",
            name = "send.jeugdhulp.be",
            country = "FR",
            maxFileSizeBytes = 70 * MIB,
            maxExpireSeconds = 10 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,5,25",
            expireTimesCsv = "3600,86400,604800,864000",
            defaultDownloads = 5,
            defaultExpireSeconds = 604800L
        ),
        SendInstanceEntity(
            url = "https://send.cyberjake.xyz",
            name = "send.cyberjake.xyz",
            country = "US",
            maxFileSizeBytes = 10 * GIB,
            maxExpireSeconds = 30 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,4,5,10,15,25,50,100",
            expireTimesCsv = "300,3600,86400,604800,1209600,1814400,2592000",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.adminforge.de",
            name = "send.adminforge.de",
            country = "DE",
            maxFileSizeBytes = 8 * GIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 1000,
            downloadCountsCsv = "1,2,5,10,15,25,50,100,1000",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.turingpoint.de",
            name = "send.turingpoint.de",
            country = "DE",
            maxFileSizeBytes = 1 * GIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 5,
            downloadCountsCsv = "1,2,5",
            expireTimesCsv = "3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.aslaets.be",
            name = "send.aslaets.be",
            country = "DE",
            maxFileSizeBytes = 512 * MIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 3,
            downloadCountsCsv = "1,2,3",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.codespace.cz",
            name = "send.codespace.cz",
            country = "CZ",
            maxFileSizeBytes = 10 * GIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,4,5,20,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://upload.nolog.cz",
            name = "upload.nolog.cz",
            country = "CZ",
            maxFileSizeBytes = 5 * GIB,
            maxExpireSeconds = 14 * DAY,
            maxDownloads = 500,
            downloadCountsCsv = "1,2,5,10,15,25,50,100,500",
            expireTimesCsv = "3600,86400,172800,604800,864000,1209600",
            defaultDownloads = 50,
            defaultExpireSeconds = 172800L
        ),
        SendInstanceEntity(
            url = "https://dropnito.online",
            name = "dropnito.online",
            country = "CZ",
            maxFileSizeBytes = 150 * MIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,4,5,20,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 3,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://securasend.com",
            name = "securasend.com",
            country = "IS",
            maxFileSizeBytes = (2.5 * GIB).toLong(),
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 1000,
            downloadCountsCsv = "1,2,5,10,100,1000",
            expireTimesCsv = "1800,3600,43200,86400,259200,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.aurorabilisim.com",
            name = "send.aurorabilisim.com",
            country = "TR",
            maxFileSizeBytes = (2.5 * GIB).toLong(),
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,5,10,20,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.canine.tools",
            name = "send.canine.tools",
            country = "US",
            maxFileSizeBytes = 1 * GIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 100,
            downloadCountsCsv = "1,2,3,5,10,20,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.skylerszijjarto.com",
            name = "send.skylerszijjarto.com",
            country = "US",
            maxFileSizeBytes = 250 * GIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 10000,
            downloadCountsCsv = "1,2,5,10,25,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.hostnetwork.xyz",
            name = "send.hostnetwork.xyz",
            country = "DE",
            maxFileSizeBytes = 10 * GIB,
            maxExpireSeconds = 700_000L,
            maxDownloads = 999999,
            downloadCountsCsv = "1,2,5,10,25,50,100",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        ),
        SendInstanceEntity(
            url = "https://send.blablalinux.be",
            name = "send.blablalinux.be",
            country = "BE",
            maxFileSizeBytes = 512 * MIB,
            maxExpireSeconds = 7 * DAY,
            maxDownloads = 10,
            downloadCountsCsv = "1,2,3,5,10",
            expireTimesCsv = "300,3600,86400,604800",
            defaultDownloads = 1,
            defaultExpireSeconds = DAY
        )
    )
}
