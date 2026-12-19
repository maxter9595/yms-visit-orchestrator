package com.yms.orchestrator.integration;

/**
 * Abstraction over a physical gate controller. The mock {@link GateAdapter}
 * persists state in the DB; a production implementation would talk to a real
 * controller (HTTP / Modbus / PLC) without changing {@code VisitService}.
 */
public interface GateController {

    void open(Long gateId);

    void close(Long gateId);
}
