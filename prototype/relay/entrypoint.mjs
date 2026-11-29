import {DurableObject} from 'cloudflare:workers';
import {createBudget, reserve} from './budget.mjs';

export {default} from './worker.mjs';

export class CatalogueBudget extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    createBudget(ctx.storage.sql);
  }

  reserve() {
    return reserve(this.ctx.storage.sql, Date.now());
  }
}
