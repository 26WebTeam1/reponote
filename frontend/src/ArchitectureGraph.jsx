import React, { useMemo, useRef, useState } from "react";
import {
  ReactFlow,
  Background,
  Controls,
  Handle,
  Position,
} from "@xyflow/react";
import dagre from "@dagrejs/dagre";
import "@xyflow/react/dist/style.css";

function StructureNode({ data, selected }) {
  return (
    <div className={"graph-node" + (selected ? " is-selected" : "")}>
      <Handle type="target" position={Position.Top} />
      <strong>{data.title}</strong>
      <small>{data.file}</small>
      <Handle type="source" position={Position.Bottom} />
    </div>
  );
}
const nodeTypes = { structure: StructureNode };
export function ArchitectureGraph({ analysis, explain }) {
  const [selectedId, setSelectedId] = useState(null);
  const flow = useRef(null);
  const graph = useMemo(() => {
    const layout = new dagre.graphlib.Graph().setDefaultEdgeLabel(() => ({}));
    layout.setGraph({ rankdir: "TB", nodesep: 55, ranksep: 85 });
    analysis.architecture.forEach((n) =>
      layout.setNode(n.id, { width: 250, height: 95 }),
    );
    analysis.edges.forEach((e) => layout.setEdge(e.source, e.target));
    dagre.layout(layout);
    return {
      nodes: analysis.architecture.map((n) => {
        const p = layout.node(n.id);
        return {
          id: n.id,
          type: "structure",
          initialWidth: 250,
          initialHeight: 95,
          data: n,
          position: { x: p.x - 125, y: p.y - 47.5 },
        };
      }),
      edges: analysis.edges.map((e, i) => ({
        id: "edge-" + i,
        ...e,
        type: "smoothstep",
        markerEnd: { type: "arrowclosed" },
      })),
    };
  }, [analysis]);
  if (!graph.nodes.length)
    return <p>수집한 코드에서 확인할 수 있는 구조 정보가 부족해요.</p>;
  const item = analysis.architecture.find((node) => node.id === selectedId) || analysis.architecture[0];
  const connections = graph.edges.filter((edge) => edge.source === item.id || edge.target === item.id);
  const nodeTitle = (id) => analysis.architecture.find((node) => node.id === id)?.title || id;
  const duration = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 300;
  function selectNode(id) {
    setSelectedId(id);
    const relatedIds = new Set([id]);
    analysis.edges.forEach(({ source, target }) => {
      if (source === id) relatedIds.add(target);
      if (target === id) relatedIds.add(source);
    });
    flow.current?.fitView({
      nodes: graph.nodes.filter((node) => relatedIds.has(node.id)),
      padding: 0.18,
      minZoom: 0.05,
      maxZoom: 0.9,
      duration: duration(),
    });
  }
  return (
    <>
      <div className="architecture-canvas" aria-label="프로젝트 아키텍처 도표">
        <ReactFlow
          nodes={graph.nodes.map((node) => ({ ...node, selected: node.id === item.id }))}
          edges={graph.edges.map((edge) => {
            const connected = edge.source === item.id || edge.target === item.id;
            return {
              ...edge,
              label: undefined,
              ariaLabel: `${nodeTitle(edge.source)} → ${nodeTitle(edge.target)}${edge.label ? `: ${edge.label}` : ""}`,
              className: connected ? "graph-edge-highlighted" : undefined,
              style: connected ? { stroke: "#8355d8", strokeWidth: 2.5 } : undefined,
              markerEnd: connected ? { ...edge.markerEnd, color: "#8355d8" } : edge.markerEnd,
              zIndex: connected ? 1 : 0,
            };
          })}
          nodeTypes={nodeTypes}
          fitView
          nodesDraggable={false}
          nodesConnectable={false}
          onInit={(instance) => { flow.current = instance; }}
          onNodeClick={(_, node) => selectNode(node.id)}
          minZoom={0.2}
          maxZoom={1.6}
        >
          <Background />
          <Controls showInteractive={false} />
        </ReactFlow>
      </div>
      <div className="graph-accessible">
        <label>
          구성 요소
          <select
            value={item.id}
            onChange={(e) => selectNode(e.target.value)}
          >
            {analysis.architecture.map((n) => (
              <option key={n.id} value={n.id}>
                {n.title}
              </option>
            ))}
          </select>
        </label>
        <button className="btn soft" onClick={() => flow.current?.fitView({ padding: 0.2, duration: duration() })}>
          전체 흐름 보기
        </button>
      </div>
      <div className="structure-explanation">
        <h3>{item.title}</h3>
        <p>{explain(item.description)}</p>
        {connections.length > 0 && (
          <div className="graph-connections">
            <h4>연결 흐름</h4>
            <ul>
              {connections.map((edge) => (
                <li key={edge.id}>
                  <strong>{nodeTitle(edge.source)} → {nodeTitle(edge.target)}</strong>
                  {edge.label && <span>{edge.label}</span>}
                </li>
              ))}
            </ul>
          </div>
        )}
        {item.code && (
          <a href={"#/project/" + analysis.projectId + "/code/" + item.code}>
            연결된 코드 보기
          </a>
        )}
      </div>
    </>
  );
}
