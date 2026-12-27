package com.ddownloader.app

import java.io.File

/** Finalize only an app-created hidden stage in the managed directory. */
internal object ReceiveFinalizeSprint3 {
    fun commit(directory:File,stage:File,destination:File,size:Long):File {
        val root=directory.canonicalFile
        require(size>=0&&stage.isFile&&PolishSprintRules.validReceiveStage(stage.name)&&stage.length()==size){"Invalid receive stage"}
        require(stage.canonicalFile==File(root,stage.name)){"Receive stage is outside the managed library"}
        require(destination.canonicalFile==File(root,destination.name)&&!destination.exists()&&destination.name!=stage.name&&!destination.name.startsWith(".")){"Invalid destination"}
        check(stage.renameTo(destination)){"Cannot finalize received file; retry when storage is available"}
        return destination
    }
}
