package com.tekindev.telkit.data.parser

import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ParsedBook
import java.io.File

interface BookParser {
    fun parse(file: File, fallbackTitle: String): ParsedBook
}

object BookParserFactory {
    fun forFormat(format: BookFormat): BookParser = when (format) {
        BookFormat.EPUB -> EpubBookParser()
        BookFormat.PDF -> PdfBookParser()
        BookFormat.DOCX -> DocxBookParser()
        BookFormat.TXT -> TxtBookParser()
    }
}
