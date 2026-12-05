package com.runatsu.jlptn2practice.data

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Moji辞書跳转：先尝试已安装的 Moji辞書 App（mojisho://?search=<词>），
 * 未安装则用浏览器打开 Moji 网页版搜索。
 * scheme 与网页地址格式与 iOS 版一致（来自公开的词典跳转配置），
 * 未在真机上验证过 App 跳转，首次使用请在手机上确认。
 */
object Moji {
    fun openWord(context: Context, word: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return
        val appIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("mojisho://?search=" + Uri.encode(trimmed)),
        )
        if (appIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(appIntent)
            return
        }
        val webUrl = "https://www.mojidict.com/searchText/" + Uri.encode(trimmed)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
    }
}
