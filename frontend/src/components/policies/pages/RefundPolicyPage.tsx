import React from "react";
import PolicyLayout from "../PolicyLayout";
import { POLICIES } from "../policyContent";

export const RefundPolicyPage: React.FC = () => {
  const policy = POLICIES["refund-policy"];
  return <PolicyLayout policy={policy} />;
};

export default RefundPolicyPage;
