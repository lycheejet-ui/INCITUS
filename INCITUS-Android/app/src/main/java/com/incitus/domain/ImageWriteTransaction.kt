package com.incitus.domain

/** 未完成编码或发布时回收文件 / Pending URI;清理异常不覆盖原始失败。 */
internal inline fun writeShareImage(
    write: () -> Boolean,
    publish: () -> Boolean = { true },
    discard: () -> Unit
): Boolean {
    var committed = false
    try {
        committed = write() && publish()
        return committed
    } finally {
        if (!committed) runCatching { discard() }
    }
}
