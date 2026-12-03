from celery import Celery

from shared.config import get_settings

redis_url = get_settings().redis_url.get_secret_value()
celery_app = Celery(
    "background_worker",
    broker=redis_url,
    backend=redis_url,
    include=["background_worker.tasks"],
)
celery_app.conf.update(
    accept_content=["json"],
    task_serializer="json",
    result_serializer="json",
    task_acks_late=True,
    task_reject_on_worker_lost=True,
    worker_prefetch_multiplier=1,
    task_soft_time_limit=20,
    task_time_limit=30,
    broker_connection_retry_on_startup=True,
)
