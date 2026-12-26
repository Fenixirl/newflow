"""Structured logging setup with automatic secret redaction."""
import logging
import re

_SECRET_PATTERN = re.compile(
    r"(Bearer\s+)[A-Za-z0-9\-._~+/=]+|(freellmapi-[A-Za-z0-9\-_]+)|(sk-[A-Za-z0-9\-_]{12,})",
    re.IGNORECASE,
)


class SecretRedactionFilter(logging.Filter):
    """Prevents tokens and API keys from leaking into application logs."""

    def filter(self, record: logging.LogRecord) -> bool:
        try:
            rendered = record.getMessage()
            redacted = _SECRET_PATTERN.sub("[REDACTED]", rendered)
            if redacted != rendered:
                record.msg = redacted
                record.args = ()
        except Exception:
            # Never break logging if a record cannot be formatted.
            pass
        return True


def configure_logging(level: str = "INFO") -> None:
    root = logging.getLogger()
    root.setLevel(level.upper())
    if not root.handlers:
        handler = logging.StreamHandler()
        handler.setFormatter(
            logging.Formatter("%(asctime)s | %(levelname)-7s | %(name)s | %(message)s")
        )
        root.addHandler(handler)
    redactor = SecretRedactionFilter()
    for handler in root.handlers:
        if not any(isinstance(f, SecretRedactionFilter) for f in handler.filters):
            handler.addFilter(redactor)
