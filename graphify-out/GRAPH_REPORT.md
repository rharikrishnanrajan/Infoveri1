# Graph Report - legaldoc  (2026-12-11)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 67 nodes · 86 edges · 14 communities (6 shown, 8 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Community 0
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13

## God Nodes (most connected - your core abstractions)
1. `scripts` - 5 edges
2. `react` - 4 edges
3. `DmsBackendApplicationTests` - 3 edges
4. `DmsBackendApplication` - 3 edges
5. `react-dom` - 3 edges
6. `rules` - 3 edges
7. `vite` - 3 edges
8. `@vitejs/plugin-react` - 3 edges
9. `App()` - 2 edges
10. `react@^19.3.1` - 2 edges

## Surprising Connections (you probably didn't know these)
- None detected - all connections are within the same source files.

## Import Cycles
- None detected.

## Communities (14 total, 8 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.21
Nodes (6): dependencies, react@^19.3.1, react-dom@^19.3.1, App(), react, react-dom

### Community 2 - "Community 2"
Cohesion: 0.33
Nodes (5): plugins, rules, react/only-export-components, react/rules-of-hooks, $schema

### Community 5 - "Community 5"
Cohesion: 0.40
Nodes (4): name, private, type, version

### Community 6 - "Community 6"
Cohesion: 0.40
Nodes (5): devDependencies, oxlint@^1.94.0, @vitejs/devtools@^0.8.3, oxlint, @vitejs/devtools

### Community 7 - "Community 7"
Cohesion: 0.40
Nodes (4): vite@^8.4.0, @vitejs/plugin-react@^6.3.0, vite, @vitejs/plugin-react

### Community 8 - "Community 8"
Cohesion: 0.40
Nodes (5): scripts, build, dev, lint, preview

## Knowledge Gaps
- **1 isolated node(s):** `com.legaldms:dms-backend`
  These have ≤1 connection - possible missing edges. (Counts symbols only; 20 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **8 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `react` connect `Community 0` to `Community 5`?**
  _High betweenness centrality (0.087) - this node is a cross-community bridge._
- **What connects `com.legaldms:dms-backend` to the rest of the system?**
  _1 weakly-connected nodes found - possible missing edges._
- **Why does `devDependencies` connect `Community 6` to `Community 5`, `Community 7`, `Community 9`, `Community 10`, `Community 11`, `Community 12`?**
  _High betweenness centrality (0.073) - this node is a cross-community bridge._
- **Why does `scripts` connect `Community 8` to `Community 5`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._