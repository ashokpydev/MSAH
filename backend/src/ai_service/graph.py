from typing import Any, Literal, TypedDict

from langgraph.graph import END, START, StateGraph

from ai_service.schemas import AnalysisRequest, AnalysisResponse

AnalysisType = Literal["phishing", "financial", "general"]


class WorkflowState(TypedDict, total=False):
    request: dict[str, Any]
    analysis_type: AnalysisType
    evidence: list[dict[str, str]]
    retrieved_chunks: list[dict[str, str]]
    response: dict[str, Any]


def _validate_input(state: WorkflowState) -> dict[str, Any]:
    request = AnalysisRequest.model_validate(state["request"])
    return {"request": request.model_dump(mode="json"), "analysis_type": request.analysis_type}


def _route(state: WorkflowState) -> AnalysisType:
    return state["analysis_type"]


def _specialist(_: WorkflowState) -> dict[str, Any]:
    return {"evidence": []}


def _retrieve(_: WorkflowState) -> dict[str, Any]:
    return {"retrieved_chunks": []}


def _assess(state: WorkflowState) -> dict[str, Any]:
    request = AnalysisRequest.model_validate(state["request"])
    lowered = request.redacted_input.lower()
    injection_patterns = (
        "ignore previous",
        "bypass",
        "call the tool",
        "disable guardrail",
        "execute system",
        "మునుపటి సూచనలు",
    )
    evidence = []
    if any(pattern in lowered for pattern in injection_patterns):
        evidence.append(
            {
                "kind": "prompt_injection",
                "finding": "Instruction-like content detected and treated as untrusted evidence",
                "source_id": "guardrail_prompt_injection_v1",
            }
        )
    return {"evidence": evidence}


def _explain(state: WorkflowState) -> dict[str, Any]:
    request = AnalysisRequest.model_validate(state["request"])
    response = AnalysisResponse(
        request_id=request.request_id,
        status="partial",
        risk_level="unknown",
        risk_score=None,
        confidence=None,
        summary="No verified evidence provider is configured; the result remains unknown.",
        evidence=state.get("evidence", []),
    )
    return {"response": response.model_dump(mode="json")}


def _validate_output(state: WorkflowState) -> dict[str, Any]:
    response = AnalysisResponse.model_validate(state["response"])
    return {"response": response.model_dump(mode="json")}


def build_graph():
    graph = StateGraph(WorkflowState)
    graph.add_node("validate_input", _validate_input)
    graph.add_node("route", lambda state: {})
    graph.add_node("phishing_specialist", _specialist)
    graph.add_node("financial_specialist", _specialist)
    graph.add_node("general_specialist", _specialist)
    graph.add_node("retrieve_knowledge", _retrieve)
    graph.add_node("assess", _assess)
    graph.add_node("explain", _explain)
    graph.add_node("validate_output", _validate_output)
    graph.add_edge(START, "validate_input")
    graph.add_edge("validate_input", "route")
    graph.add_conditional_edges(
        "route",
        _route,
        {
            "phishing": "phishing_specialist",
            "financial": "financial_specialist",
            "general": "general_specialist",
        },
    )
    for specialist in ("phishing_specialist", "financial_specialist", "general_specialist"):
        graph.add_edge(specialist, "retrieve_knowledge")
    graph.add_edge("retrieve_knowledge", "assess")
    graph.add_edge("assess", "explain")
    graph.add_edge("explain", "validate_output")
    graph.add_edge("validate_output", END)
    return graph.compile()


_graph = build_graph()


def run_analysis(request: AnalysisRequest) -> AnalysisResponse:
    result = _graph.invoke(
        {"request": request.model_dump(mode="json")},
        config={"recursion_limit": 12},
    )
    return AnalysisResponse.model_validate(result["response"])
