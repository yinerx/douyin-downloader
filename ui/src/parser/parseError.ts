/** 解析失败。definitive 为 false 时，调用方可以换一条途径再试。 */
export class ParseError extends Error {
  readonly definitive: boolean;

  constructor(message: string, definitive = true) {
    super(message);
    this.name = "ParseError";
    this.definitive = definitive;
  }
}
