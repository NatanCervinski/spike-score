import importlib.util
import pathlib

LAMBDAS_DIR = pathlib.Path(__file__).parent.parent


def load_handler_module(function_dir: str, module_name: str):
    """
    Carrega o handler.py de uma lambda sob um nome de módulo único.

    connect/handler.py e disconnect/handler.py têm o mesmo nome (cada um é
    empacotado no seu próprio zip pelo Terraform), então um import comum pelo
    sys.path colidiria entre os dois.
    """
    path = LAMBDAS_DIR / function_dir / "handler.py"
    spec = importlib.util.spec_from_file_location(module_name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module
