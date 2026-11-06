import React from "react";
import PolicyLayout from "../PolicyLayout";
import { POLICIES } from "../policyContent";

export const OperatingRegulationsPage: React.FC = () => {
  const policy = POLICIES["operating-regulations"];
  return <PolicyLayout policy={policy} />;
};

export default OperatingRegulationsPage;
