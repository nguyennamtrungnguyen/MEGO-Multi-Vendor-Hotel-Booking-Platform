import React from "react";
import PolicyLayout from "../PolicyLayout";
import { POLICIES } from "../policyContent";

export const BestPricePage: React.FC = () => {
  const policy = POLICIES["best-price"];
  return <PolicyLayout policy={policy} />;
};

export default BestPricePage;
